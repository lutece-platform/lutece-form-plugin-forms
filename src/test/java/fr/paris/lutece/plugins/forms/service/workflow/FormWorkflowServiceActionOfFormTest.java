/*
 * Copyright (c) 2002-2026, City of Paris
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

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import fr.paris.lutece.api.user.User;
import fr.paris.lutece.plugins.forms.business.Form;
import fr.paris.lutece.plugins.forms.business.FormHome;
import fr.paris.lutece.plugins.forms.business.FormResponse;
import fr.paris.lutece.plugins.workflowcore.business.action.Action;
import fr.paris.lutece.portal.business.user.AdminUser;
import fr.paris.lutece.portal.service.workflow.WorkflowService;
import fr.paris.lutece.test.LuteceTestCase;
import jakarta.enterprise.inject.Vetoed;

/**
 * L01-1: a response keeps its states in the former workflows of its form; only an action the current workflow of the form offers on the response is
 * accepted, not an action of a former workflow
 */
public class FormWorkflowServiceActionOfFormTest extends LuteceTestCase
{
    private static final int ID_CURRENT_WORKFLOW = 2;
    private static final int ID_ACTION_CURRENT = 20;
    private static final int ID_ACTION_FORMER = 10;

    private Form _form;
    private FormResponse _formResponse;

    @BeforeEach
    protected void createForm( )
    {
        _form = new Form( );
        _form.setTitle( "FormWorkflowServiceActionOfFormTest" );
        _form.setBreadcrumbName( "forms.horizontalBreadcrumb" );
        _form.setIdWorkflow( ID_CURRENT_WORKFLOW );
        FormHome.create( _form );
        _formResponse = new FormResponse( );
        _formResponse.setId( 1234 );
        _formResponse.setFormId( _form.getId( ) );
    }

    @AfterEach
    protected void removeForm( )
    {
        FormHome.remove( _form.getId( ) );
    }

    @Test
    public void testOnlyTheActionsOfTheCurrentWorkflowAreAccepted( ) throws Exception
    {
        FormWorkflowServiceImpl service = serviceWith( new StubWorkflowService( ) );
        User user = new AdminUser( );

        assertTrue( service.isActionOfFormWorkflow( _formResponse, ID_ACTION_CURRENT, user ) );
        assertFalse( service.isActionOfFormWorkflow( _formResponse, ID_ACTION_FORMER, user ), "action of a former workflow of the form" );
        assertFalse( service.isActionOfFormWorkflow( _formResponse, 999, user ), "unknown action" );
    }

    @Test
    public void testAFormWithoutWorkflowAcceptsNoAction( ) throws Exception
    {
        _form.setIdWorkflow( 0 );
        FormHome.update( _form );
        FormWorkflowServiceImpl service = serviceWith( new StubWorkflowService( ) );

        assertFalse( service.isActionOfFormWorkflow( _formResponse, ID_ACTION_CURRENT, new AdminUser( ) ) );
        assertFalse( service.isActionOfFormWorkflow( null, ID_ACTION_CURRENT, new AdminUser( ) ) );
    }

    private static FormWorkflowServiceImpl serviceWith( WorkflowService workflowService ) throws ReflectiveOperationException
    {
        FormWorkflowServiceImpl service = new FormWorkflowServiceImpl( );
        Field field = FormWorkflowServiceImpl.class.getDeclaredField( "_workflowService" );
        field.setAccessible( true );
        field.set( service, workflowService );
        return service;
    }

    /**
     * The workflow service: the current workflow offers ID_ACTION_CURRENT, the former one ID_ACTION_FORMER
     */
    @Vetoed
    private static final class StubWorkflowService extends WorkflowService
    {
        @Override
        public boolean isAvailable( )
        {
            return true;
        }

        @Override
        public Collection<Action> getActions( int nIdResource, String strResourceType, int nIdWorkflow, User user )
        {
            List<Action> listActions = new ArrayList<>( );
            Action action = new Action( );
            action.setId( nIdWorkflow == ID_CURRENT_WORKFLOW ? ID_ACTION_CURRENT : ID_ACTION_FORMER );
            listActions.add( action );
            return listActions;
        }
    }
}
