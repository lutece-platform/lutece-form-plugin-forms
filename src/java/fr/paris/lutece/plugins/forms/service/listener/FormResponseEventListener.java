/*
 * Copyright (c) 2002-2025, City of Paris
 * All rights reserved.
 *
 * Redistribution and use in source and binary forms, with or without
 * modification, are permitted provided that the following conditions
 * are met:
 *
 *  1. Redistributions of source code must retain the above copyright notice
 *     and the following disclaimer.
 *
 *  2. Redistributions in binary form must reproduce the above copyright notice
 *     and the following disclaimer in the documentation and/or other materials
 *     provided with the distribution.
 *
 *  3. Neither the name of 'Mairie de Paris' nor 'Lutece' nor the names of its
 *     contributors may be used to endorse or promote products derived from
 *     this software without specific prior written permission.
 *
 * THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS "AS IS"
 * AND ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE
 * IMPLIED WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE
 * ARE DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT HOLDERS OR CONTRIBUTORS BE
 * LIABLE FOR ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL, EXEMPLARY, OR
 * CONSEQUENTIAL DAMAGES (INCLUDING, BUT NOT LIMITED TO, PROCUREMENT OF
 * SUBSTITUTE GOODS OR SERVICES; LOSS OF USE, DATA, OR PROFITS; OR BUSINESS
 * INTERRUPTION) HOWEVER CAUSED AND ON ANY THEORY OF LIABILITY, WHETHER IN
 * CONTRACT, STRICT LIABILITY, OR TORT (INCLUDING NEGLIGENCE OR OTHERWISE)
 * ARISING IN ANY WAY OUT OF THE USE OF THIS SOFTWARE, EVEN IF ADVISED OF THE
 * POSSIBILITY OF SUCH DAMAGE.
 *
 * License 1.0
 */
package fr.paris.lutece.plugins.forms.service.listener;

import fr.paris.lutece.plugins.forms.business.FormResponse;
import fr.paris.lutece.plugins.forms.business.FormResponseHome;
import fr.paris.lutece.plugins.forms.business.form.search.IndexerAction;
import fr.paris.lutece.plugins.forms.service.FormsPlugin;
import fr.paris.lutece.plugins.forms.service.event.FormResponseEvent;
import fr.paris.lutece.plugins.forms.service.search.IFormSearchIndexer;
import fr.paris.lutece.plugins.workflowcore.service.event.ResourceDeletionStartedEvent;
import fr.paris.lutece.portal.service.event.EventAction;
import fr.paris.lutece.portal.service.event.Type;
import fr.paris.lutece.portal.business.event.ResourceEvent;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import jakarta.enterprise.event.ObservesAsync;
import jakarta.inject.Inject;
import java.sql.Timestamp;

@ApplicationScoped
public class FormResponseEventListener
{
    private static final Logger LOGGER = LogManager.getLogger( );
    private static final String CONSTANT_FORM_RESPONSE_LISTENER_NAME = "formResponseEventListener";
    @Inject
    IFormSearchIndexer _formSearchIndexer;

    /**
     * Return the listener service name.
     *
     * @return the name
     */
    public String getName( )
    {
        return CONSTANT_FORM_RESPONSE_LISTENER_NAME;
    }

    /**
     * handle the event for the added formResponse
     * 
     * @param event
     *            the event for the added formResponse
     */
    public void addedFormResponse( @ObservesAsync @Type(EventAction.CREATE) FormResponseEvent event )
    {
    	indexFormResponse( event.getFormResponseId(), IndexerAction.TASK_CREATE );
    }

    /**
     * handle the event for the deleted formResponse
     * 
     * @param event
     *            the event for the deleted formResponse
     */
    public void deletedFormResponse( @ObservesAsync @Type(EventAction.REMOVE) FormResponseEvent event )
    {
        deletedFormResponse( event.getFormResponseId() );
    }

    /**
     * handle the event for the deleted formResponse
     *
     * @param event
     *            the event for the deleted event
     */
    public void deletedResource( @Observes @Type(EventAction.REMOVE) ResourceEvent event )
    {
        Integer nIdFormResponse = getFormResponseId( event );

        if ( nIdFormResponse != null )
        {
            deletedFormResponse( nIdFormResponse );
        }
    }
    
    /**
     * Handles the formResponse deletion event.
     *
     * @param event
     *            the resource deletion started event
     */
    public void onResourceDeletionStarted( @Observes ResourceDeletionStartedEvent event )
    {
        if ( checkResourceType( event.getResourceType( ) ) )
        {
        	FormResponse response = FormResponseHome.findByPrimaryKey( event.getResourceId( ) );
        	if ( response != null )
        	{
                response.setStatus( FormResponse.STATUS_DELETING );
                FormResponseHome.update( response );
        	}
        }
    }

    /**
     * handle the event for the deleted formResponse
     *
     * @param nIdFormResponse
     *            the id for the updated formResponse
     */
    private void deletedFormResponse( int nIdFormResponse )
    {
        indexFormResponse( nIdFormResponse, IndexerAction.TASK_DELETE );
    }

    /**
     * handle the event for the updated formResponse
     * 
     * @param event
     *            the event for the updated formResponse
     */
    public void updatedFormResponse( @ObservesAsync @Type(EventAction.UPDATE) FormResponseEvent event )
    {
        updateFormResponse( event.getFormResponseId(), event.isUpdateDateFormResponse() );
    }

    /**
     * handle the event for the updated formResponse
     *
     * @param event
     *            the event for the updated event
     */
    public void updatedResource( @Observes @Type(EventAction.UPDATE) ResourceEvent event )
    {
        Integer nIdFormResponse = getFormResponseId( event );

        if ( nIdFormResponse != null )
        {
            updateFormResponse( nIdFormResponse, true );
        }
    }

    /**
     * handle the event for the updated formResponse
     *
     * @param nIdFormResponse
     *            the id for the updated formResponse
     */
    private void updateFormResponse( int nIdFormResponse, boolean updateDateFormResponse )
    {
        if ( updateDateFormResponse && !updateDateFormResponse( nIdFormResponse ) )
        {
            // its own event deletes it from the index
            LOGGER.debug( "The form response {} was removed since its update, it is not indexed", nIdFormResponse );
            return;
        }
        indexFormResponse( nIdFormResponse, IndexerAction.TASK_MODIFY );
    }

    /**
     * Update the date update of the forms response
     *
     * @param idResource
     *            the idResource
     * @return false if the form response no longer exists
     */
    static boolean updateDateFormResponse( int idResource )
    {
        FormResponse response = FormResponseHome.findByPrimaryKey( idResource );
        if ( response == null )
        {
            return false;
        }
        response.setUpdate( new Timestamp( new java.util.Date( ).getTime( ) ) );
        FormResponseHome.update( response );
        return true;
    }

    /**
     * Gives the id of the form response of a resource event. The listeners are synchronous: an id that is not the one of a form response
     * (e.g. the wildcard * of a plugin acting on all the resources of a type) is ignored, so that it does not break the request of the
     * plugin that fired the event.
     *
     * @param event
     *            the resource event
     * @return the id of the form response, or null if the event does not concern one form response
     */
    static Integer getFormResponseId( ResourceEvent event )
    {
        if ( !FormResponse.RESOURCE_TYPE.equals( event.getTypeResource( ) ) )
        {
            return null;
        }

        try
        {
            return Integer.valueOf( event.getIdResource( ) );
        }
        catch( NumberFormatException e )
        {
            LOGGER.debug( "Resource event ignored: {} is not the id of a form response", event.getIdResource( ) );

            return null;
        }
    }

    /**
     * Checks whether the resource type concerns a form response.
     *
     * @param resourceType
     *        the resource type to check
     * @return true if the resource type concerns a form response
     */
    private boolean checkResourceType( String resourceType )
    {
        return FormResponse.RESOURCE_TYPE.equals( resourceType );
    }

    /**
     * Requests indexing of the form response.
     *
     * @param idFormResponse the id of the form response
     * @param nIdTask the type of task
     */
    private void indexFormResponse( int idFormResponse, int nIdTask )
    {
        _formSearchIndexer.indexDocument( idFormResponse, nIdTask, FormsPlugin.getPlugin( ) );
    }

}
