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
package fr.paris.lutece.plugins.forms.web.admin;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Field;

import java.util.ArrayList;
import java.util.Map;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.jboss.weld.proxy.WeldClientProxy;

import fr.paris.lutece.plugins.forms.business.Form;
import fr.paris.lutece.plugins.forms.business.FormHome;
import fr.paris.lutece.plugins.forms.business.FormResponse;
import fr.paris.lutece.plugins.forms.business.FormResponseHome;
import fr.paris.lutece.portal.business.rbac.RBACRole;
import fr.paris.lutece.portal.business.user.AdminUser;
import fr.paris.lutece.portal.util.mvc.admin.MVCAdminJspBean;
import fr.paris.lutece.test.AdminUserUtils;
import fr.paris.lutece.test.LuteceTestCase;
import fr.paris.lutece.test.mocks.MockHttpServletRequest;
import fr.paris.lutece.test.mocks.MockHttpServletResponse;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.inject.Inject;

/**
 * The tasks form of a workflow action is the screen of the action: it is shown only to an agent who may process the action on the response (state,
 * workgroups, prerequisites, permission on the action), not to every agent who may read the response
 */
public class MultiviewTaskFormAuthorizationTest extends LuteceTestCase
{
    private static final String ROLE_FORMS_MANAGER = "forms_manager";

    @Inject
    private MultiviewFormResponseDetailsJspBean _bean;
    private Form _form;
    private FormResponse _formResponse;

    @BeforeEach
    protected void createResponse( )
    {
        _form = new Form( );
        _form.setTitle( "MultiviewTaskFormAuthorizationTest" );
        _form.setBreadcrumbName( "forms.horizontalBreadcrumb" );
        FormHome.create( _form );

        _formResponse = new FormResponse( );
        _formResponse.setFormId( _form.getId( ) );
        _formResponse.setGuid( "guid" );
        _formResponse.setFromSave( false );
        _formResponse.setSteps( new ArrayList<>( ) );
        FormResponseHome.create( _formResponse );
    }

    @AfterEach
    protected void removeResponse( )
    {
        FormResponseHome.remove( _formResponse.getId( ) );
        FormHome.remove( _form.getId( ) );
    }

    /**
     * An agent who may read the response but not process the action (here: no workflow can process it) is sent back to the details of the response
     * instead of getting the tasks form of the action
     */
    @Test
    public void testTasksFormRefusedWhenTheActionCannotBeProcessed( ) throws Exception
    {
        RedirectCapturingResponse response = new RedirectCapturingResponse( );
        MultiviewFormResponseDetailsJspBean bean = beanWritingTo( response );
        MockHttpServletRequest request = newRequest( );
        bean.init( request, MultiviewFormResponseDetailsJspBean.RIGHT_FORMS_MULTIVIEW );

        bean.getTaskForm( request );

        String strLocation = response.getRedirectLocation( );
        assertTrue( strLocation != null, "The tasks form must not be shown" );
        assertTrue( strLocation.contains( "view=view_form_response_details" ), strLocation );
        assertTrue( strLocation.contains( "id_form_response=" + _formResponse.getId( ) ), strLocation );
    }

    /**
     * The bean behind the session scoped proxy, with the response the controller would give it (processController needs a Bean Validation provider
     * that the test classpath does not have)
     */
    private MultiviewFormResponseDetailsJspBean beanWritingTo( HttpServletResponse response ) throws ReflectiveOperationException
    {
        MultiviewFormResponseDetailsJspBean bean = (MultiviewFormResponseDetailsJspBean) ( (WeldClientProxy) _bean ).getMetadata( ).getContextualInstance( );
        Field fieldResponse = MVCAdminJspBean.class.getDeclaredField( "_response" );
        fieldResponse.setAccessible( true );
        fieldResponse.set( bean, response );
        return bean;
    }

    private MockHttpServletRequest newRequest( )
    {
        AdminUser user = new AdminUser( );
        user.setRoles( Map.of( ROLE_FORMS_MANAGER, new RBACRole( ROLE_FORMS_MANAGER, ROLE_FORMS_MANAGER ) ) );

        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.addParameter( "id_form_response", String.valueOf( _formResponse.getId( ) ) );
        request.addParameter( "id_action", "1" );
        AdminUserUtils.registerAdminUserWithRight( request, user, MultiviewFormResponseDetailsJspBean.RIGHT_FORMS_MULTIVIEW );
        return request;
    }

    /**
     * The mock response keeps no header: the redirection is kept here
     */
    private static final class RedirectCapturingResponse extends MockHttpServletResponse
    {
        private String _strRedirectLocation;

        @Override
        public void sendRedirect( String strLocation )
        {
            _strRedirectLocation = strLocation;
        }

        String getRedirectLocation( )
        {
            return _strRedirectLocation;
        }
    }
}
