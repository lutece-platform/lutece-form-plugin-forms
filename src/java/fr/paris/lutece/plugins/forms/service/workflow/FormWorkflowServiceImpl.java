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
package fr.paris.lutece.plugins.forms.service.workflow;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

import fr.paris.lutece.api.user.User;
import fr.paris.lutece.plugins.forms.business.Form;
import fr.paris.lutece.plugins.forms.business.FormResponse;
import fr.paris.lutece.plugins.forms.business.FormHome;
import fr.paris.lutece.plugins.workflowcore.business.action.Action;
import fr.paris.lutece.plugins.workflowcore.business.state.State;
import fr.paris.lutece.plugins.workflowcore.business.workflow.Workflow;
import fr.paris.lutece.plugins.workflowcore.business.workflow.WorkflowFilter;
import fr.paris.lutece.plugins.workflowcore.service.resource.IResourceHistoryService;
import fr.paris.lutece.plugins.workflowcore.service.resource.IResourceWorkflowService;
import fr.paris.lutece.plugins.workflowcore.service.resource.ResourceHistoryService;
import fr.paris.lutece.plugins.workflowcore.service.resource.ResourceWorkflowService;
import fr.paris.lutece.plugins.workflowcore.service.workflow.IWorkflowService;
import fr.paris.lutece.portal.business.user.AdminUser;
import fr.paris.lutece.portal.service.workflow.WorkflowService;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.inject.literal.NamedLiteral;
import jakarta.enterprise.inject.spi.CDI;
import jakarta.inject.Inject;

/**
 * This class represents a workflow service for the forms
 *
 */
@ApplicationScoped
public class FormWorkflowServiceImpl implements IFormWorkflowService
{
    public static final String BEAN_NAME = "forms.formWorkflowService";
    private static final int REMOVAL_CHUNK_SIZE = 1000;

    @Inject
    private WorkflowService _workflowService;
    /**
     * {@inheritDoc}
     */
    @Override
    public void doProcessActionOnFormCreation( Form form, FormResponse formResponse )
    {
        int nIdWorkflow = form.getIdWorkflow( );
        int nIdFormResponse = formResponse.getId( );

        if ( nIdWorkflow > 0 && _workflowService.isAvailable( ) )
        {
            _workflowService.getState( nIdFormResponse, FormResponse.RESOURCE_TYPE, nIdWorkflow, form.getId( ) );
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void removeResources( int nIdWorkflow, int nIdForm, AdminUser adminUser )
    {
        if ( _workflowService.isAvailable( ) )
        {
            List<Integer> listIdWorkflowState = getListIdWorkflowState( nIdWorkflow, adminUser );
            List<Integer> listIdResources = _workflowService.getAuthorizedResourceList( FormResponse.RESOURCE_TYPE, nIdWorkflow, listIdWorkflowState, nIdForm,
                    (User) adminUser );

            _workflowService.doRemoveWorkFlowResourceByListId( listIdResources, FormResponse.RESOURCE_TYPE, nIdWorkflow );
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void removeResourcesOfResponses( int nIdForm, List<Integer> listIdFormResponse )
    {
        if ( !_workflowService.isAvailable( ) || listIdFormResponse.isEmpty( ) )
        {
            return;
        }

        // looked up here only : forms runs without the workflow plugin, and the services of the core list the enabled workflows only, while the
        // former workflow of a form may be disabled
        IWorkflowService workflowCoreService = CDI.current( ).select( IWorkflowService.class,
                NamedLiteral.of( fr.paris.lutece.plugins.workflowcore.service.workflow.WorkflowService.BEAN_SERVICE ) ).get( );
        IResourceWorkflowService resourceWorkflowService = CDI.current( ).select( IResourceWorkflowService.class,
                NamedLiteral.of( ResourceWorkflowService.BEAN_SERVICE ) ).get( );
        IResourceHistoryService resourceHistoryService = CDI.current( ).select( IResourceHistoryService.class,
                NamedLiteral.of( ResourceHistoryService.BEAN_SERVICE ) ).get( );

        for ( Workflow workflow : workflowCoreService.getListWorkflowsByFilter( new WorkflowFilter( ) ) )
        {
            // by chunks : some databases limit the number of parameters of a query
            for ( int nStart = 0; nStart < listIdFormResponse.size( ); nStart += REMOVAL_CHUNK_SIZE )
            {
                List<Integer> listChunk = new ArrayList<>(
                        listIdFormResponse.subList( nStart, Math.min( nStart + REMOVAL_CHUNK_SIZE, listIdFormResponse.size( ) ) ) );

                // the removal loads every task of the workflow and visits each history : it only runs on a workflow that holds some of these
                // responses, either as a resource or through a history left after the resource went
                if ( !resourceWorkflowService.getListIdStateByListId( listChunk, workflow.getId( ), FormResponse.RESOURCE_TYPE, nIdForm ).isEmpty( )
                        || !resourceHistoryService.getListHistoryIdByListIdResourceId( listChunk, FormResponse.RESOURCE_TYPE, workflow.getId( ) )
                                .isEmpty( ) )
                {
                    _workflowService.doRemoveWorkFlowResourceByListId( listChunk, FormResponse.RESOURCE_TYPE, workflow.getId( ) );
                }
            }
        }
    }

    /**
     * Retrieves the list of state identifiers for the specified workflow. The list is filtered depending on the permissions of the specified user.
     * 
     * @param nIdWorkflow
     *            the workflow id
     * 
     * @param adminUser
     *            the user
     * 
     * @return the list of workflow state identifiers
     */
    private List<Integer> getListIdWorkflowState( int nIdWorkflow, AdminUser adminUser )
    {
        List<Integer> listIdState = new ArrayList<>( );
        Collection<State> collState = _workflowService.getAllStateByWorkflow( nIdWorkflow, (User) adminUser );

        for ( State state : collState )
        {
            listIdState.add( state.getId( ) );
        }

        return listIdState;
    }


    /**
     * {@inheritDoc}
     */
    @Override
    public boolean isActionOfFormWorkflow( FormResponse formResponse, int nIdAction, User user )
    {
        Form form = ( formResponse != null ) ? FormHome.findByPrimaryKey( formResponse.getFormId( ) ) : null;

        if ( form == null || form.getIdWorkflow( ) <= 0 || !_workflowService.isAvailable( ) )
        {
            return false;
        }

        Collection<Action> listActions = _workflowService.getActions( formResponse.getId( ), FormResponse.RESOURCE_TYPE, form.getIdWorkflow( ), user );

        return listActions != null && listActions.stream( ).anyMatch( action -> action.getId( ) == nIdAction );
    }
}
