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

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.Map;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import fr.paris.lutece.plugins.forms.business.Form;
import fr.paris.lutece.plugins.forms.business.FormHome;
import fr.paris.lutece.plugins.forms.service.FormsResourceIdService;
import fr.paris.lutece.portal.business.rbac.RBACRole;
import fr.paris.lutece.portal.business.user.AdminUser;
import fr.paris.lutece.portal.service.admin.AccessDeniedException;
import fr.paris.lutece.test.AdminUserUtils;
import fr.paris.lutece.test.LuteceTestCase;
import fr.paris.lutece.test.mocks.MockHttpServletRequest;
import jakarta.inject.Inject;

/**
 * Settings screens of a form (publication of the questions, export, multiview, workflow): the RBAC permission of the screen and the workgroup of the
 * form are both required
 */
public class FormSettingsPermissionTest extends LuteceTestCase
{
    private static final String ROLE_FORMS_MANAGER = "forms_manager";
    private static final String WORKGROUP_OTHER = "FormSettingsPermissionTest_wg";

    @Inject
    private FormJspBean _formBean;
    @Inject
    private FormExportJspBean _exportBean;
    @Inject
    private FormMultiviewConfigJspBean _multiviewBean;
    @Inject
    private FormWorkflowConfigJspBean _workflowConfigBean;

    private Form _formOfAll;
    private Form _formOfOtherWorkgroup;

    @BeforeEach
    protected void createForms( )
    {
        _formOfAll = createForm( "FormSettingsPermissionTest all", null );
        _formOfOtherWorkgroup = createForm( "FormSettingsPermissionTest other", WORKGROUP_OTHER );
    }

    @AfterEach
    protected void removeForms( )
    {
        FormHome.remove( _formOfAll.getId( ) );
        FormHome.remove( _formOfOtherWorkgroup.getId( ) );
    }

    /**
     * The publication of the questions needs the permission of its screen, not only the workgroup
     */
    @Test
    public void testPublicationOfTheQuestionsNeedsThePermission( )
    {
        MockHttpServletRequest request = newRequest( new AdminUser( ), _formOfAll );
        assertThrows( AccessDeniedException.class, ( ) -> _formBean.doModifyFormQuestionsPublication( request ) );
    }

    /**
     * A form of a workgroup the user does not belong to is refused by the export and multiview screens, even with the permission (the
     * actions check the same way, through checkFormPermission, after their security token)
     */
    @Test
    public void testExportAndMultiviewNeedTheWorkgroup( )
    {
        assertThrows( AccessDeniedException.class, ( ) -> _exportBean.getManageExport( newRequest( managerUser( ), _formOfOtherWorkgroup ) ) );
        assertThrows( AccessDeniedException.class, ( ) -> _multiviewBean.getManageMultiview( newRequest( managerUser( ), _formOfOtherWorkgroup ) ) );
    }

    /**
     * The workflow settings of a form of another workgroup are refused, even with the permission
     */
    @Test
    public void testWorkflowSettingsNeedTheWorkgroup( )
    {
        assertThrows( AccessDeniedException.class,
                ( ) -> _workflowConfigBean.getManageMultiview( newRequest( managerUser( ), _formOfOtherWorkgroup ) ) );
    }

    /**
     * The permission and the workgroup together are accepted
     */
    @Test
    public void testPermissionAndWorkgroupAccepted( )
    {
        assertDoesNotThrow( ( ) -> _exportBean.checkFormPermission( _formOfAll.getId( ), FormsResourceIdService.PERMISSION_MODIFY_PARAMS,
                newRequest( managerUser( ), _formOfAll ), null ) );
        assertThrows( AccessDeniedException.class, ( ) -> _exportBean.checkFormPermission( _formOfOtherWorkgroup.getId( ),
                FormsResourceIdService.PERMISSION_MODIFY_PARAMS, newRequest( managerUser( ), _formOfOtherWorkgroup ), null ) );
    }

    private static Form createForm( String strTitle, String strWorkgroup )
    {
        Form form = new Form( );
        form.setTitle( strTitle );
        form.setBreadcrumbName( "forms.horizontalBreadcrumb" );
        form.setWorkgroup( strWorkgroup );
        FormHome.create( form );
        return form;
    }

    private static AdminUser managerUser( )
    {
        AdminUser user = new AdminUser( );
        user.setRoles( Map.of( ROLE_FORMS_MANAGER, new RBACRole( ROLE_FORMS_MANAGER, ROLE_FORMS_MANAGER ) ) );
        return user;
    }

    private static MockHttpServletRequest newRequest( AdminUser user, Form form )
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.addParameter( "id_form", String.valueOf( form.getId( ) ) );
        AdminUserUtils.registerAdminUserWithRight( request, user, ModifyEntryJspBean.RIGHT_MANAGE_FORMS );
        return request;
    }
}
