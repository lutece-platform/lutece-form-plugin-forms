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
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.jboss.weld.proxy.WeldClientProxy;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import fr.paris.lutece.plugins.forms.business.Form;
import fr.paris.lutece.plugins.forms.business.FormHome;
import fr.paris.lutece.plugins.forms.business.form.FormParameters;
import fr.paris.lutece.plugins.forms.business.form.filter.FormFilterForms;
import fr.paris.lutece.plugins.forms.business.form.panel.FormPanel;
import fr.paris.lutece.plugins.forms.business.form.panel.configuration.FormPanelConfiguration;
import fr.paris.lutece.plugins.forms.business.form.panel.configuration.IFormPanelConfiguration;
import fr.paris.lutece.plugins.forms.export.ExportServiceManager;
import fr.paris.lutece.plugins.forms.service.FormPanelConfigIdService;
import fr.paris.lutece.plugins.forms.util.FormMultiviewFormsNameConstants;
import fr.paris.lutece.plugins.forms.web.form.filter.display.impl.AbstractFormFilterDisplay;
import fr.paris.lutece.plugins.forms.web.form.filter.display.impl.FormFilterDisplayForms;
import fr.paris.lutece.plugins.forms.web.form.panel.display.IFormPanelDisplay;
import fr.paris.lutece.portal.business.rbac.RBAC;
import fr.paris.lutece.portal.business.rbac.RBACHome;
import fr.paris.lutece.portal.business.rbac.RBACRole;
import fr.paris.lutece.portal.business.user.AdminUser;
import fr.paris.lutece.portal.service.admin.AccessDeniedException;
import fr.paris.lutece.portal.service.security.ISecurityTokenService;
import fr.paris.lutece.portal.util.mvc.admin.MVCAdminJspBean;
import fr.paris.lutece.test.AdminUserUtils;
import fr.paris.lutece.test.LuteceTestCase;
import fr.paris.lutece.test.mocks.MockHttpServletRequest;
import fr.paris.lutece.test.mocks.MockHttpServletResponse;
import jakarta.inject.Inject;

/**
 * Panel shown and exported by the multiview: always a panel the present user may view
 */
public class MultiviewFormsJspBeanPanelTest extends LuteceTestCase
{
    private static final String RIGHT_MULTIVIEW = "FORMS_MULTIVIEW";
    private static final String ROLE_FORMS_MANAGER = "forms_manager";
    private static final String ROLE_GLOBAL_ACTION = "forms_multiview_test_export";
    private static final String ROLE_PANEL = "forms_multiview_test_panel";
    private static final String PANEL_ALL = "panel_test_all";
    private static final String PANEL_ALLOWED = "panel_test_allowed";
    private static final String ACTION_EXPORT = "doExportResponses";

    @Inject
    private MultiviewFormsJspBean _proxy;
    @Inject
    private ISecurityTokenService _securityTokenService;
    private Form _form;
    private final List<Integer> _listIdRbac = new ArrayList<>( );

    @BeforeEach
    protected void createData( )
    {
        _form = new Form( );
        _form.setTitle( "MultiviewFormsJspBeanPanelTest" );
        _form.setBreadcrumbName( "forms.horizontalBreadcrumb" );
        FormHome.create( _form );
        grant( ROLE_PANEL, IFormPanelConfiguration.RESOURCE_TYPE, PANEL_ALLOWED, FormPanelConfigIdService.PERMISSION_VIEW );
        grant( ROLE_GLOBAL_ACTION, "GLOBAL_FORMS_ACTION", "*", "*" );
    }

    @AfterEach
    protected void removeData( ) throws Exception
    {
        _listIdRbac.forEach( RBACHome::remove );
        FormHome.remove( _form.getId( ) );
        for ( String strField : new String [ ] {
                "_listFormColumn", "_listFormFilterDisplay", "_listFormColumnDisplay", "_listFormPanelDisplay", "_formPanelDisplayActive"
        } )
        {
            field( MultiviewFormsJspBean.class, strField ).set( bean( ), null );
        }
        field( MultiviewFormsJspBean.class, "_nIdUser" ).set( bean( ), 0 );
    }

    /**
     * The active panel of the session is replaced by the first authorized one when the user may not view it
     */
    @Test
    public void testActivePanelIsAnAuthorizedOne( ) throws Exception
    {
        IFormPanelDisplay panelAll = panel( PANEL_ALL, 1, true );
        IFormPanelDisplay panelAllowed = panel( PANEL_ALLOWED, 2, false );
        keepPanels( panelAll, panelAllowed );

        display( request( ROLE_PANEL ) );

        assertEquals( PANEL_ALLOWED, activePanel( ).getTechnicalCode( ) );
        assertTrue( activePanel( ).isActive( ) );
        assertFalse( panelAll.isActive( ) );
        assertEquals( PANEL_ALLOWED, field( MultiviewFormsJspBean.class, "_strSelectedPanelTechnicalCode" ).get( bean( ) ) );
    }

    /**
     * An authorized active panel is kept
     */
    @Test
    public void testAuthorizedActivePanelIsKept( ) throws Exception
    {
        grant( ROLE_PANEL, IFormPanelConfiguration.RESOURCE_TYPE, PANEL_ALL, FormPanelConfigIdService.PERMISSION_VIEW );
        keepPanels( panel( PANEL_ALL, 1, false ), panel( PANEL_ALLOWED, 2, true ) );

        display( request( ROLE_PANEL ) );

        assertEquals( PANEL_ALLOWED, activePanel( ).getTechnicalCode( ) );
    }

    /**
     * A user without any authorized panel has no active panel
     */
    @Test
    public void testNoAuthorizedPanel( ) throws Exception
    {
        keepPanels( panel( PANEL_ALL, 1, true ) );

        display( request( ROLE_GLOBAL_ACTION ) );

        assertNull( activePanel( ) );
    }

    /**
     * The columns, the filters and the panels are built again for another user
     */
    @Test
    public void testAnotherUserGetsTheirOwnFilters( ) throws Exception
    {
        keepPanels( panel( PANEL_ALLOWED, 1, true ) );
        Object listFilters = field( MultiviewFormsJspBean.class, "_listFormFilterDisplay" ).get( bean( ) );

        display( request( ROLE_PANEL ) );
        assertSame( listFilters, field( MultiviewFormsJspBean.class, "_listFormFilterDisplay" ).get( bean( ) ) );

        MockHttpServletRequest request = request( ROLE_PANEL, 4242 );
        display( request );
        assertNotSame( listFilters, field( MultiviewFormsJspBean.class, "_listFormFilterDisplay" ).get( bean( ) ) );
    }

    /**
     * The export is refused on a panel the user may not view, even when they may view the responses of the form
     */
    @Test
    public void testExportOfAPanel( ) throws Exception
    {
        keepPanels( panel( PANEL_ALL, 1, true ), panel( PANEL_ALLOWED, 2, false ) );
        assertThrows( AccessDeniedException.class, this::export );

        keepPanels( panel( PANEL_ALL, 1, false ), panel( PANEL_ALLOWED, 2, true ) );
        try
        {
            export( );
        }
        catch( AccessDeniedException e )
        {
            throw new AssertionError( "refused: " + e.getMessage( ), e );
        }
        catch( RuntimeException e )
        {
            // only the access is checked: the page needs the admin macros, which the tests do not load
        }
    }

    /**
     * An export asked before the page was built for the user shows the page, with nothing exported
     */
    @Test
    public void testExportBeforeThePageOfTheUser( ) throws Exception
    {
        keepPanels( panel( PANEL_ALL, 1, true ), panel( PANEL_ALLOWED, 2, false ) );
        Object listFilters = field( MultiviewFormsJspBean.class, "_listFormFilterDisplay" ).get( bean( ) );
        try
        {
            // refused on this panel for the user the page was built for, see testExportOfAPanel
            export( 4242 );
        }
        catch( RuntimeException e )
        {
            // The page needs the admin macros, which the tests do not load
        }

        assertNotSame( listFilters, field( MultiviewFormsJspBean.class, "_listFormFilterDisplay" ).get( bean( ) ) );
        assertEquals( 4242, field( MultiviewFormsJspBean.class, "_nIdUser" ).get( bean( ) ) );
    }

    private void export( ) throws Exception
    {
        export( 0 );
    }

    private void export( int nIdUser ) throws Exception
    {
        MockHttpServletRequest request = request( ROLE_PANEL, nIdUser );
        request.setMethod( "POST" );
        request.addParameter( "format_export", ExportServiceManager.getInstance( ).getRefListFormatExport( ).get( 0 ).getCode( ) );
        request.addParameter( "token", _securityTokenService.getToken( request, ACTION_EXPORT ) );
        _proxy.init( request, RIGHT_MULTIVIEW );
        _proxy.doExportResponses( request );
    }

    private void display( MockHttpServletRequest request ) throws Exception
    {
        _proxy.init( request, RIGHT_MULTIVIEW );
        field( MVCAdminJspBean.class, "_response" ).set( bean( ), new MockHttpServletResponse( ) );
        try
        {
            _proxy.getMultiviewFormsView( request );
        }
        catch( RuntimeException e )
        {
            // The page itself needs the admin macros, which the tests do not load: only the state of the bean matters here
            if ( !e.toString( ).toLowerCase( ).contains( "freemarker" ) )
            {
                throw e;
            }
        }
    }

    private void keepPanels( IFormPanelDisplay... panels ) throws Exception
    {
        FormFilterForms formFilter = new FormFilterForms( );
        FormFilterDisplayForms filterDisplay = new FormFilterDisplayForms( );
        filterDisplay.setFormFilter( formFilter );
        Method setValue = AbstractFormFilterDisplay.class.getDeclaredMethod( "setValue", String.class );
        setValue.setAccessible( true );
        setValue.invoke( filterDisplay, String.valueOf( _form.getId( ) ) );
        Map<String, Object> mapParameters = new HashMap<>( );
        mapParameters.put( FormMultiviewFormsNameConstants.FILTER_ID_FORM, String.valueOf( _form.getId( ) ) );
        FormParameters parameters = new FormParameters( );
        parameters.setFormParametersMap( mapParameters );
        formFilter.setFormParameters( parameters );

        field( MultiviewFormsJspBean.class, "_listFormColumn" ).set( bean( ), new ArrayList<>( ) );
        field( MultiviewFormsJspBean.class, "_listFormColumnDisplay" ).set( bean( ), new ArrayList<>( ) );
        field( MultiviewFormsJspBean.class, "_listFormFilterDisplay" ).set( bean( ), new ArrayList<>( List.of( filterDisplay ) ) );
        field( MultiviewFormsJspBean.class, "_listFormPanelDisplay" ).set( bean( ), new ArrayList<>( List.of( panels ) ) );
        for ( IFormPanelDisplay panel : panels )
        {
            if ( panel.isActive( ) )
            {
                field( MultiviewFormsJspBean.class, "_formPanelDisplayActive" ).set( bean( ), panel );
            }
        }
    }

    private static IFormPanelDisplay panel( String strCode, int nPosition, boolean bActive )
    {
        FormPanel formPanel = new FormPanel( );
        FormPanelConfiguration configuration = new FormPanelConfiguration( strCode, nPosition, strCode, new ArrayList<>( ) );
        formPanel.setFormPanelConfiguration( configuration );
        formPanel.setListFormPanelInitializer( new ArrayList<>( ) );
        formPanel.setFormResponseItemList( new ArrayList<>( ) );
        IFormPanelDisplay display = configuration.getFormPanelDisplay( formPanel );
        display.setActive( bActive );
        return display;
    }

    private void grant( String strRole, String strType, String strId, String strPermission )
    {
        RBAC rbac = new RBAC( );
        rbac.setRoleKey( strRole );
        rbac.setResourceTypeKey( strType );
        rbac.setResourceId( strId );
        rbac.setPermissionKey( strPermission );
        _listIdRbac.add( RBACHome.create( rbac ).getRBACId( ) );
    }

    private static MockHttpServletRequest request( String strRole )
    {
        return request( strRole, 0 );
    }

    private static MockHttpServletRequest request( String strRole, int nIdUser )
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        AdminUser user = new AdminUser( );
        user.setUserId( nIdUser );
        Map<String, RBACRole> roles = new HashMap<>( );
        for ( String strKey : new String [ ] {
                strRole, ROLE_GLOBAL_ACTION, ROLE_FORMS_MANAGER
        } )
        {
            roles.put( strKey, new RBACRole( strKey, strKey ) );
        }
        user.setRoles( roles );
        AdminUserUtils.registerAdminUserWithRight( request, user, RIGHT_MULTIVIEW );
        return request;
    }

    private IFormPanelDisplay activePanel( ) throws Exception
    {
        return (IFormPanelDisplay) field( MultiviewFormsJspBean.class, "_formPanelDisplayActive" ).get( bean( ) );
    }

    private Object bean( )
    {
        return ( _proxy instanceof WeldClientProxy ) ? ( (WeldClientProxy) _proxy ).getMetadata( ).getContextualInstance( ) : _proxy;
    }

    private static Field field( Class<?> beanClass, String strName ) throws ReflectiveOperationException
    {
        Field field = beanClass.getDeclaredField( strName );
        field.setAccessible( true );
        return field;
    }
}
