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
package fr.paris.lutece.plugins.forms.business;

import java.util.ArrayList;
import java.util.List;

import fr.paris.lutece.plugins.forms.service.cache.FormsCacheService;
import fr.paris.lutece.portal.service.plugin.Plugin;
import fr.paris.lutece.portal.service.plugin.PluginService;
import fr.paris.lutece.util.ReferenceList;
import fr.paris.lutece.util.sql.TransactionManager;
import jakarta.enterprise.inject.spi.CDI;

/**
 * This class provides instances management methods (create, find, ...) for FormDisplay objects
 */
public final class FormDisplayHome
{
    // Static variable pointed at the DAO instance
    private static IFormDisplayDAO _dao = CDI.current( ).select( IFormDisplayDAO.class ).get( );
    private static FormsCacheService _cache = CDI.current( ).select( FormsCacheService.class ).get( );
    private static Plugin _plugin = PluginService.getPlugin( "forms" );

    /**
     * Private constructor - this class need not be instantiated
     */
    private FormDisplayHome( )
    {
    }

    /**
     * Create an instance of the formDisplay class
     * 
     * @param formDisplay
     *            The instance of the FormDisplay which contains the informations to store
     * @return The instance of formDisplay which has been created with its primary key.
     */
    public static FormDisplay create( FormDisplay formDisplay )
    {
        _dao.insert( formDisplay, _plugin );
        _cache.resetCache( );
        return formDisplay;
    }

    /**
     * Update of the formDisplay which is specified in parameter
     * 
     * @param formDisplay
     *            The instance of the FormDisplay which contains the data to store
     * @return The instance of the formDisplay which has been updated
     */
    public static FormDisplay update( FormDisplay formDisplay )
    {
        _dao.store( formDisplay, _plugin );
        _cache.resetCache( );
        return formDisplay;
    }

    /**
     * Remove the formDisplay whose identifier is specified in parameter
     * 
     * @param nKey
     *            The formDisplay Id
     */
    public static void remove( int nKey )
    {
        _dao.delete( nKey, _plugin );
        _cache.resetCache( );
    }

    /**
     * Returns an instance of a formDisplay whose identifier is specified in parameter
     * 
     * @param nKey
     *            The formDisplay primary key
     * @return an instance of FormDisplay
     */
    public static FormDisplay findByPrimaryKey( int nKey )
    {
        String cacheKey = _cache.getFormDisplayCacheKey( nKey );
        FormDisplay formDisplay = ( FormDisplay ) _cache.get( cacheKey );
        if ( formDisplay == null )
        {
            formDisplay = _dao.load( nKey, _plugin );
            if ( formDisplay != null )
            {
                _cache.put( cacheKey, formDisplay );
            }
        }
        if ( formDisplay != null )
        {
            initConditionalDisplayForFormDisplay( formDisplay );
        }
        return formDisplay;
    }

    /**
     * Load the data of all the formDisplay objects and returns them as a list
     * 
     * @return the list which contains the data of all the formDisplay objects
     */
    public static List<FormDisplay> getFormDisplayList( )
    {
        List<FormDisplay> result = _dao.selectFormDisplayList( _plugin );
        for ( FormDisplay formDisplay : result )
        {
            initConditionalDisplayForFormDisplay( formDisplay );
        }
        return result;
    }

    /**
     * Load the data of all the formDisplay that are direct children of a given parent and returns them as a list
     * 
     * @param nIdStep
     *            The step primary key
     * @param nIdParent
     *            The parent primary key
     * @return the list which contains the data of all the formDisplay objects by parent
     */
    public static List<FormDisplay> getFormDisplayListByParent( int nIdStep, int nIdParent )
    {
        String cacheKey = _cache.getFormDisplayListByParentCacheKey( nIdStep, nIdParent );
        @SuppressWarnings( "unchecked" )
        List<FormDisplay> result = ( List<FormDisplay> ) _cache.get( cacheKey );
        if ( result == null )
        {
            result = _dao.selectFormDisplayListByParent( nIdStep, nIdParent, _plugin );
            if ( result != null )
            {
                _cache.put( cacheKey, result );	
            }
        }
        for ( FormDisplay formDisplay : result )
        {
            initConditionalDisplayForFormDisplay( formDisplay );
        }
        // A copy: the cached list is shared by every reader when the cache returns its own instance (Hazelcast near cache)
        return new ArrayList<>( result );
    }
    
    /**
     * Load the data of all the formDisplay from a form step and returns them as a list ordered by export order
     * @param nIdStep
     * @param nIdParent TODO
     * @return
     */
    public static List<FormDisplay> getFormDisplayListByParentOrderByQuestionExportDisplayOrder( int nIdStep, int nIdParent )
    {
        List<FormDisplay> result = _dao.selectFormDisplayListByParentOrderByQuestionExportDisplayOrder(nIdStep, nIdParent, _plugin);
        for ( FormDisplay formDisplay : result )
        {
            initConditionalDisplayForFormDisplay( formDisplay );
        }
        return result;
    }

    /**
     * Load the data of all the FormDisplay objects of type "Group" linked to a given FormStep and returns them as a referenceList
     * 
     * @param nIdStep
     *            the step identifier
     * @return the referenceList which contains the data of all the Display objects of group type
     */
    public static ReferenceList getGroupDisplayReferenceListByStep( int nIdStep )
    {
        return _dao.selectGroupDisplayReferenceListByStep( nIdStep, _plugin );
    }

    /**
     * Return the FormDisplay associated to the given parameters
     * 
     * @param nIdForm
     *            The identifier of the Form to match
     * @param nIdStep
     *            The identifier of the Step to match
     * @param nIdComposite
     *            The identifier of the Composite to match
     * @return the formDisplay associated to the given parameters
     */
    public static FormDisplay getFormDisplayByFormStepAndComposite( int nIdForm, int nIdStep, int nIdComposite )
    {
        String cacheKey = _cache.getFormDisplayByFormStepAndCompositeKey( nIdForm, nIdStep, nIdComposite );
        FormDisplay formDisplay = ( FormDisplay ) _cache.get( cacheKey );
        if ( formDisplay == null )
        {
            formDisplay = _dao.selectFormdisplayByFormStepAndComposite( nIdForm, nIdStep, nIdComposite, _plugin );
            if ( formDisplay != null )
            {
                _cache.put( cacheKey, formDisplay );
            }
        }
        if ( formDisplay != null )
        {
            initConditionalDisplayForFormDisplay( formDisplay );
        }
        return formDisplay;
    }

    /**
     * Inits the Conditional display for a given form display
     * 
     * @param formDisplay
     *            the form display to init
     */
    public static void initConditionalDisplayForFormDisplay( FormDisplay formDisplay )
    {
        List<Control> listDisplayControl = ControlHome.getControlByControlTargetAndType( formDisplay.getId( ), ControlType.CONDITIONAL );

        if ( !listDisplayControl.isEmpty( ) )
        {
            formDisplay.setDisplayControl( listDisplayControl.get( 0 ) );
        }

        List<Control> listValidationControl = ControlHome.getControlByQuestionAndType( formDisplay.getCompositeId( ), ControlType.VALIDATION.getLabel( ) );

        if ( !listValidationControl.isEmpty( ) )
        {
            formDisplay.setValidationControlList( listValidationControl );
        }
    }

    /**
     * Return the FormDisplay associated to the given parameters
     * 
     * @param nIdForm
     *            The identifier of the Form to match
     * @return the formDisplay associated to the given parameters
     */
    public static List<FormDisplay> getFormDisplayByForm( int nIdForm )
    {
        return _dao.selectFormDisplayListByForm( nIdForm, _plugin );
    }

    /**
     * Returns the highest display identifier of a form
     * 
     * @param nIdForm
     *            The identifier of the form
     * @return the highest display identifier, 0 if the form has no display
     */
    public static int getMaxIdDisplayByForm( int nIdForm )
    {
        return _dao.selectMaxIdDisplayByForm( nIdForm, _plugin );
    }

    /**
     * Loads the displays of a parent display of a step from the database, never through the cache: for the code that computes or renumbers the
     * positions. The cache may hold an order older than the last change committed, and a list read inside a transaction must not be put in the
     * shared cache.
     *
     * @param nIdStep
     *            the step
     * @param nIdParent
     *            the parent display, 0 for the root of the step
     * @return the displays, ordered by position
     */
    public static List<FormDisplay> getFormDisplayListByParentFromDatabase( int nIdStep, int nIdParent )
    {
        List<FormDisplay> listDisplay = _dao.selectFormDisplayListByParent( nIdStep, nIdParent, _plugin );
        listDisplay.forEach( FormDisplayHome::initConditionalDisplayForFormDisplay );
        return listDisplay;
    }

    /**
     * Loads a display from the database, never through the cache: to check, under the lock of its step, that it was not moved or removed meanwhile
     *
     * @param nKey
     *            the display
     * @return the display, null if it does not exist
     */
    public static FormDisplay findByPrimaryKeyFromDatabase( int nKey )
    {
        return _dao.load( nKey, _plugin );
    }

    /**
     * Locks a step until the end of the current transaction
     *
     * @param nIdStep
     *            the step
     * @throws IllegalStateException
     *             if no transaction is in progress: the lock would be released at once
     * @return false if the step does not exist (anymore): nothing is locked
     */
    public static boolean lockStep( int nIdStep )
    {
        if ( !TransactionManager.isTransactionInProgress( _plugin ) )
        {
            throw new IllegalStateException( "The step " + nIdStep + " can only be locked in a transaction" );
        }
        return _dao.lockStep( nIdStep, _plugin );
    }
}
