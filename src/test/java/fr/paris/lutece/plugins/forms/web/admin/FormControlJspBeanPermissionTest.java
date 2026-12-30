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

import static org.junit.jupiter.api.Assertions.assertThrows;

import java.lang.reflect.Field;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;

import fr.paris.lutece.plugins.forms.business.Control;
import fr.paris.lutece.plugins.forms.business.ControlType;
import fr.paris.lutece.plugins.forms.business.Form;
import fr.paris.lutece.plugins.forms.business.FormHome;
import fr.paris.lutece.plugins.forms.business.Question;
import fr.paris.lutece.plugins.forms.business.QuestionHome;
import fr.paris.lutece.plugins.forms.business.Step;
import fr.paris.lutece.plugins.forms.business.StepHome;
import fr.paris.lutece.portal.business.rbac.RBACRole;
import fr.paris.lutece.portal.business.user.AdminUser;
import fr.paris.lutece.portal.service.admin.AccessDeniedException;
import fr.paris.lutece.portal.web.admin.AdminFeaturesPageJspBean;
import fr.paris.lutece.test.AdminUserUtils;
import fr.paris.lutece.test.LuteceTestCase;
import fr.paris.lutece.test.mocks.MockHttpServletRequest;

/**
 * Permission on the form of the step and of the control kept in the session, when the request names no form
 */
public class FormControlJspBeanPermissionTest extends LuteceTestCase
{
    private static final String ROLE_SUPER_ADMIN = "super_admin";

    private Form _form;
    private Step _step;

    @BeforeEach
    protected void createData( )
    {
        _form = new Form( );
        _form.setTitle( "FormControlJspBeanPermissionTest" );
        _form.setBreadcrumbName( "forms.horizontalBreadcrumb" );
        FormHome.create( _form );

        _step = new Step( );
        _step.setTitle( "Step" );
        _step.setDescription( "" );
        _step.setIdForm( _form.getId( ) );
        _step.setInitial( true );
        StepHome.create( _step );
    }

    @AfterEach
    protected void removeData( )
    {
        StepHome.remove( _step.getId( ) );
        FormHome.remove( _form.getId( ) );
    }

    @Test
    public void testRefusedWithoutThePermission( ) throws Exception
    {
        FormControlJspBean bean = beanWithSessionControl( );
        MockHttpServletRequest request = request( new AdminUser( ) );

        assertThrows( AccessDeniedException.class, ( ) -> bean.getModifyControl( request ) );
        assertThrows( AccessDeniedException.class, ( ) -> bean.getModifyConditionControl( request ) );
        assertThrows( AccessDeniedException.class, ( ) -> bean.doModifyControl( request ) );
    }

    /**
     * The form of the control is checked as well as the one of the step
     */
    @Test
    public void testRefusedOnTheFormOfTheControl( ) throws Exception
    {
        Question question = new Question( );
        question.setTitle( "Question" );
        question.setCode( "question_permission" );
        question.setColumnTitle( "Question" );
        question.setDescription( "" );
        question.setIdStep( _step.getId( ) );
        QuestionHome.create( question );
        try
        {
            FormControlJspBean bean = beanWithSessionControl( );
            setField( FormControlJspBean.class, bean, "_step", null );
            Field field = FormControlJspBean.class.getDeclaredField( "_control" );
            field.setAccessible( true );
            ( (Control) field.get( bean ) ).setListIdQuestion( new HashSet<>( Set.of( question.getId( ) ) ) );
            MockHttpServletRequest request = request( new AdminUser( ) );

            assertThrows( AccessDeniedException.class, ( ) -> bean.doModifyControl( request ) );
        }
        finally
        {
            QuestionHome.remove( question.getId( ) );
        }
    }

    @Test
    public void testNotRefusedWithThePermission( ) throws Exception
    {
        FormControlJspBean bean = beanWithSessionControl( );
        AdminUser user = new AdminUser( );
        Map<String, RBACRole> roles = new HashMap<>( );
        roles.put( ROLE_SUPER_ADMIN, new RBACRole( ROLE_SUPER_ADMIN, ROLE_SUPER_ADMIN ) );
        user.setRoles( roles );
        MockHttpServletRequest request = request( user );

        assertNotRefused( ( ) -> bean.getModifyControl( request ) );
        assertNotRefused( ( ) -> bean.getModifyConditionControl( request ) );
        assertNotRefused( ( ) -> bean.doModifyControl( request ) );
    }

    /**
     * Run a page allowed to the user: it may fail later (macros and services the test does not load), never on the access
     */
    private static void assertNotRefused( Executable page )
    {
        try
        {
            page.execute( );
        }
        catch( AccessDeniedException e )
        {
            throw new AssertionError( "refused: " + e.getMessage( ), e );
        }
        catch( Throwable e )
        {
            // only the access is checked
        }
    }

    private static MockHttpServletRequest request( AdminUser user )
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        AdminUserUtils.registerAdminUserWithRight( request, user, ModifyEntryJspBean.RIGHT_MANAGE_FORMS );
        return request;
    }

    private FormControlJspBean beanWithSessionControl( ) throws ReflectiveOperationException
    {
        Control control = new Control( );
        control.setControlType( ControlType.TRANSITION.getLabel( ) );
        FormControlJspBean bean = new FormControlJspBean( );
        setField( AdminFeaturesPageJspBean.class, bean, "_locale", Locale.FRENCH );
        setField( FormControlJspBean.class, bean, "_control", control );
        setField( FormControlJspBean.class, bean, "_controlType", ControlType.TRANSITION );
        setField( FormControlJspBean.class, bean, "_step", _step );
        return bean;
    }

    private static void setField( Class<?> clazz, Object bean, String strFieldName, Object value ) throws ReflectiveOperationException
    {
        Field field = clazz.getDeclaredField( strFieldName );
        field.setAccessible( true );
        field.set( bean, value );
    }
}
