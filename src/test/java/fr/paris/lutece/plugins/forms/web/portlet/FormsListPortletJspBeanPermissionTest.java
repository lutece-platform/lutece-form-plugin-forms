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
package fr.paris.lutece.plugins.forms.web.portlet;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Field;
import java.sql.Timestamp;
import java.util.Map;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import fr.paris.lutece.plugins.forms.business.Form;
import fr.paris.lutece.plugins.forms.business.FormHome;
import fr.paris.lutece.plugins.forms.business.portlet.FormsListPortlet;
import fr.paris.lutece.plugins.forms.business.portlet.FormsListPortletHome;
import fr.paris.lutece.portal.business.rbac.RBACRole;
import fr.paris.lutece.portal.business.user.AdminUser;
import fr.paris.lutece.portal.service.admin.AccessDeniedException;
import fr.paris.lutece.test.AdminUserUtils;
import fr.paris.lutece.test.LuteceTestCase;
import fr.paris.lutece.test.mocks.MockHttpServletRequest;
import jakarta.enterprise.inject.spi.CDI;

/**
 * Forms list portlet: the permission on the portlet type is required to create or modify it, and only a form the screen offers (active, of the
 * workgroups of the administrator) can be added to its list
 */
public class FormsListPortletJspBeanPermissionTest extends LuteceTestCase
{
    private static final String RIGHT_MANAGE_ADMIN_SITE = "CORE_ADMIN_SITE";
    private static final String ROLE_ALL_SITE_MANAGER = "all_site_manager";
    private static final String WORKGROUP_OTHER = "FormsListPortletJspBeanPermissionTest_wg";

    private Form _formOfAll;
    private Form _formOfOtherWorkgroup;

    @BeforeEach
    protected void createForms( )
    {
        _formOfAll = createForm( "FormsListPortletJspBeanPermissionTest all", null );
        _formOfOtherWorkgroup = createForm( "FormsListPortletJspBeanPermissionTest other", WORKGROUP_OTHER );
    }

    @AfterEach
    protected void removeForms( )
    {
        FormHome.remove( _formOfAll.getId( ) );
        FormHome.remove( _formOfOtherWorkgroup.getId( ) );
    }

    /**
     * A form of another workgroup, or a missing form, is not added to the list of the portlet
     */
    @Test
    public void testOnlyTheOfferedFormsAreAdded( ) throws Exception
    {
        FormsListPortletJspBean bean = newBean( new AdminUser( ) );
        FormsListPortlet portlet = new FormsListPortlet( );
        setPortlet( bean, portlet );

        bean.updatePortletForm( addRequest( _formOfOtherWorkgroup.getId( ) ) );
        bean.updatePortletForm( addRequest( 987654321 ) );
        bean.updatePortletForm( addRequest( _formOfAll.getId( ) ) );

        assertFalse( portlet.getFormsIdList( ).contains( _formOfOtherWorkgroup.getId( ) ), "form of another workgroup" );
        assertFalse( portlet.getFormsIdList( ).contains( 987654321 ), "missing form" );
        assertTrue( portlet.getFormsIdList( ).contains( _formOfAll.getId( ) ), "form offered by the screen" );
    }

    /**
     * Without the permission on the portlet type, the creation is refused with the access denied message
     */
    @Test
    public void testCreationNeedsThePermissionOnThePortletType( ) throws Exception
    {
        FormsListPortletJspBean bean = newBean( new AdminUser( ) );
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.addParameter( "page_id", "1" );
        request.addParameter( "portlet_name", "FormsListPortletJspBeanPermissionTest" );

        String strUrl = bean.doCreate( request );

        assertTrue( strUrl.contains( "AdminMessage" ), strUrl );
    }

    /**
     * Without the permission on the portlet type, the creation screen shows the access denied message instead of the list of the forms (F14-1)
     */
    @Test
    public void testCreationScreenNeedsThePermissionOnThePortletType( ) throws Exception
    {
        String strHtml = newBean( new AdminUser( ) ).getCreate( screenRequest( ) );

        assertTrue( isRefused( strHtml ), strHtml );
        assertFalse( strHtml.contains( "FormsListPortletJspBeanPermissionTest all" ), "the forms must not be listed" );
    }

    /**
     * With the permission on the portlet type, the creation screen lists the forms offered
     */
    @Test
    public void testCreationScreenWithThePermissionOnThePortletType( ) throws Exception
    {
        String strHtml = newBean( new AdminUser( ), ROLE_ALL_SITE_MANAGER ).getCreate( screenRequest( ) );

        assertFalse( isRefused( strHtml ), strHtml );
        assertTrue( strHtml.contains( "FormsListPortletJspBeanPermissionTest all" ), strHtml );
    }

    /**
     * Without the permission on the portlet type, the modification screen of an existing portlet shows the access denied message; with it, the
     * screen is shown (F14-1)
     */
    @Test
    public void testModificationScreenNeedsThePermissionOnThePortletType( ) throws Exception
    {
        FormsListPortletHome home = CDI.current( ).select( FormsListPortletHome.class ).get( );
        FormsListPortlet portlet = new FormsListPortlet( );
        portlet.setPageId( 1 );
        portlet.setName( "FormsListPortletJspBeanPermissionTest" );
        home.create( portlet );
        try
        {
            MockHttpServletRequest request = screenRequest( );
            request.addParameter( "portlet_id", String.valueOf( portlet.getId( ) ) );

            String strRefused = newBean( new AdminUser( ) ).getModify( request );
            assertTrue( isRefused( strRefused ), strRefused );
            assertFalse( strRefused.contains( "FormsListPortletJspBeanPermissionTest all" ), "the forms must not be listed" );

            String strAllowed = newBean( new AdminUser( ), ROLE_ALL_SITE_MANAGER ).getModify( request );
            assertFalse( isRefused( strAllowed ), strAllowed );
            assertTrue( strAllowed.contains( "FormsListPortletJspBeanPermissionTest all" ), strAllowed );
        }
        finally
        {
            home.remove( portlet );
        }
    }

    private static MockHttpServletRequest screenRequest( )
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.addParameter( "page_id", "1" );
        request.addParameter( "portlet_type_id", new FormsListPortlet( ).getPortletTypeId( ) );
        return request;
    }

    /**
     * The refusal: the screen is replaced by the access denied alert alone (the message of the core may be empty in the test environment)
     */
    private static boolean isRefused( String strHtml )
    {
        return strHtml.startsWith( "<div class=\"alert alert-danger\" role=\"alert\">" ) && !strHtml.contains( "form-available" );
    }

    private static FormsListPortletJspBean newBean( AdminUser user, String strRole ) throws AccessDeniedException
    {
        user.setRoles( Map.of( strRole, new RBACRole( strRole, strRole ) ) );
        MockHttpServletRequest request = new MockHttpServletRequest( );
        AdminUserUtils.registerAdminUserWithRight( request, user, RIGHT_MANAGE_ADMIN_SITE );
        FormsListPortletJspBean bean = new FormsListPortletJspBean( );
        bean.init( request, RIGHT_MANAGE_ADMIN_SITE );
        return bean;
    }

    private static FormsListPortletJspBean newBean( AdminUser user ) throws AccessDeniedException
    {
        user.setRoles( Map.of( "none", new RBACRole( "none", "none" ) ) );
        MockHttpServletRequest request = new MockHttpServletRequest( );
        AdminUserUtils.registerAdminUserWithRight( request, user, RIGHT_MANAGE_ADMIN_SITE );
        FormsListPortletJspBean bean = new FormsListPortletJspBean( );
        bean.init( request, RIGHT_MANAGE_ADMIN_SITE );
        return bean;
    }

    private static void setPortlet( FormsListPortletJspBean bean, FormsListPortlet portlet ) throws ReflectiveOperationException
    {
        Field field = FormsListPortletJspBean.class.getDeclaredField( "_portlet" );
        field.setAccessible( true );
        field.set( bean, portlet );
    }

    private static MockHttpServletRequest addRequest( int nIdForm )
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.addParameter( "action", "add" );
        request.addParameter( "form_id", String.valueOf( nIdForm ) );
        return request;
    }

    private static Form createForm( String strTitle, String strWorkgroup )
    {
        Form form = new Form( );
        form.setTitle( strTitle );
        form.setBreadcrumbName( "forms.horizontalBreadcrumb" );
        form.setWorkgroup( strWorkgroup );
        form.setAvailabilityStartDate( new Timestamp( System.currentTimeMillis( ) - 86_400_000L ) );
        FormHome.create( form );
        return form;
    }
}
