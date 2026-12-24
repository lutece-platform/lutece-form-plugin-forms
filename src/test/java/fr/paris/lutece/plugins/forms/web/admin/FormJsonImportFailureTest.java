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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import fr.paris.lutece.plugins.forms.business.Form;
import fr.paris.lutece.plugins.forms.business.FormHome;
import fr.paris.lutece.plugins.forms.business.FormMessage;
import fr.paris.lutece.plugins.forms.business.FormMessageHome;
import fr.paris.lutece.plugins.forms.business.Step;
import fr.paris.lutece.plugins.forms.business.StepHome;
import fr.paris.lutece.plugins.forms.service.json.FormJsonService;
import fr.paris.lutece.portal.business.rbac.RBACRole;
import fr.paris.lutece.portal.business.user.AdminUser;
import fr.paris.lutece.portal.service.security.SecurityTokenService;
import fr.paris.lutece.portal.service.upload.MultipartItem;
import fr.paris.lutece.portal.service.upload.TemporaryFileMultipartItem;
import fr.paris.lutece.portal.util.mvc.utils.MVCUtils;
import fr.paris.lutece.portal.web.cdi.mvc.Models;
import fr.paris.lutece.portal.web.upload.MultipartHttpServletRequest;
import fr.paris.lutece.test.AdminUserUtils;
import fr.paris.lutece.util.ErrorMessage;
import fr.paris.lutece.test.LuteceTestCase;
import fr.paris.lutece.test.mocks.MockHttpServletRequest;
import fr.paris.lutece.test.mocks.MockHttpServletResponse;
import jakarta.enterprise.inject.spi.CDI;
import jakarta.inject.Inject;

/**
 * An import of a form or a step that fails on an error of the database (an AppException, for instance a derived entry type created at the same time by
 * another import) is rolled back by the transaction of the import service: the back office says so with a clear message instead of the generic error page
 */
public class FormJsonImportFailureTest extends LuteceTestCase
{
    private static final String PARAMETER_ID_FORM = "id_form";
    private static final String PARAMETER_JSON_FILE = "json_file";
    private static final String ROLE_FORMS_MANAGER = "forms_manager";
    // the response a redirection of MVCAdminJspBean writes to, set by processController in the application
    private static final String ATTRIBUTE_RESPONSE = "fr.paris.lutece.portal.util.mvc.admin.MVCAdminJspBean.response";
    // a step description longer than its column (255): the insertion of the step fails in the database with an AppException
    private static final String STEP_DESCRIPTION = "FormJsonImportFailureTestStep";
    private static final String STEP_DESCRIPTION_TOO_LONG = "x".repeat( 300 );
    // the administrator of the tests reads French
    private static final String MESSAGE_FORM_IMPORT_FAILED = "Le formulaire n'a pas pu \u00eatre import\u00e9 : rien n'a \u00e9t\u00e9 enregistr\u00e9. Un autre import \u00e9tait peut-\u00eatre en cours au m\u00eame moment : relancez l'import.";
    private static final String MESSAGE_STEP_IMPORT_FAILED = "L'\u00e9tape n'a pas pu \u00eatre import\u00e9e : rien n'a \u00e9t\u00e9 enregistr\u00e9. Un autre import \u00e9tait peut-\u00eatre en cours au m\u00eame moment : relancez l'import.";

    @Inject
    private FormJspBean _formJspBean;
    @Inject
    private FormStepJspBean _stepJspBean;
    @Inject
    private FormJsonService _formJsonService;
    @Inject
    private SecurityTokenService _securityTokenService;

    private Form _form;
    private Set<Integer> _setFormsBefore;
    private File _file;
    private AdminUser _user;

    @BeforeEach
    protected void createForm( )
    {
        _setFormsBefore = FormHome.getFormList( ).stream( ).map( Form::getId ).collect( Collectors.toSet( ) );
        _form = new Form( );
        _form.setTitle( "FormJsonImportFailureTest" );
        _form.setBreadcrumbName( "forms.horizontalBreadcrumb" );
        FormHome.create( _form );
        FormMessage formMessage = new FormMessage( );
        formMessage.setIdForm( _form.getId( ) );
        formMessage.setEndMessageDisplay( false );
        formMessage.setEndMessage( "" );
        FormMessageHome.create( formMessage );
        Step step = new Step( );
        step.setTitle( "Step" );
        step.setDescription( STEP_DESCRIPTION );
        step.setIdForm( _form.getId( ) );
        step.setInitial( true );
        step.setFinal( true );
        StepHome.create( step );
    }

    @AfterEach
    protected void removeForms( ) throws IOException
    {
        // no transaction manager in the tests: what the failed import wrote before the error is removed here
        for ( Form form : FormHome.getFormList( ) )
        {
            if ( !_setFormsBefore.contains( form.getId( ) ) )
            {
                StepHome.getStepsListByForm( form.getId( ) ).forEach( step -> StepHome.remove( step.getId( ) ) );
                FormMessageHome.removeByForm( form.getId( ) );
                FormHome.remove( form.getId( ) );
            }
        }
        if ( _file != null )
        {
            Files.deleteIfExists( _file.toPath( ) );
        }
    }

    /**
     * The import of a form that fails in the database redirects to the list of the forms with a clear error, without exception
     */
    @Test
    public void testImportFormFailingInDatabaseShowsAnError( ) throws Exception
    {
        String strJson = _formJsonService.jsonExportForm( _form.getId( ) );
        assertTrue( strJson.contains( STEP_DESCRIPTION ) );

        MultipartHttpServletRequest request = newMultipartRequest( strJson.replace( STEP_DESCRIPTION, STEP_DESCRIPTION_TOO_LONG ),
                FormJspBean.ACTION_CREATE_FORM, Map.of( ) );
        // processController initializes the bean (its locale) before the action; the bean writes the redirection to the list of the forms to the response
        _formJspBean.init( request, ModifyEntryJspBean.RIGHT_MANAGE_FORMS );
        _formJspBean.doImportJson( request );

        assertEquals( List.of( MESSAGE_FORM_IMPORT_FAILED ), errors( ) );
    }

    /**
     * The import of a step that fails in the database redirects to the list of the steps of the form with a clear error, without exception
     */
    @Test
    public void testImportStepFailingInDatabaseShowsAnError( ) throws Exception
    {
        int nIdStep = StepHome.getStepsListByForm( _form.getId( ) ).get( 0 ).getId( );
        String strJson = _formJsonService.jsonExportStep( _form.getId( ), nIdStep );
        assertTrue( strJson.contains( STEP_DESCRIPTION ) );

        MultipartHttpServletRequest request = newMultipartRequest( strJson.replace( STEP_DESCRIPTION, STEP_DESCRIPTION_TOO_LONG ), "createStep",
                Map.of( PARAMETER_ID_FORM, new String [ ] {
                        String.valueOf( _form.getId( ) )
                } ) );
        // processController initializes the bean (its locale) before the action; the bean writes the redirection to the list of the steps to the response
        _stepJspBean.init( request, ModifyEntryJspBean.RIGHT_MANAGE_FORMS );
        _stepJspBean.doImportJson( request );

        assertEquals( List.of( MESSAGE_STEP_IMPORT_FAILED ), errors( ) );
        // the step is the first thing the import writes: nothing has been added to the form
        assertEquals( 1, StepHome.getStepsListByForm( _form.getId( ) ).size( ) );
    }

    /**
     * The messages of the errors put in the model of the request
     *
     * @return the messages
     */
    private List<String> errors( )
    {
        Set<?> setErrors = CDI.current( ).select( Models.class ).get( ).get( MVCUtils.MARK_ERRORS, Set.class );
        return setErrors == null ? List.of( )
                : setErrors.stream( ).map( error -> ( (ErrorMessage) error ).getMessage( ) ).collect( Collectors.toList( ) );
    }

    /**
     * Builds the multipart request of an administrator who manages the forms, posting the JSON file
     *
     * @param strJson
     *            the content of the file
     * @param strAction
     *            the action whose token the bean checks
     * @param mapParameters
     *            the other parameters
     * @return the request
     * @throws IOException
     *             if the temporary file cannot be written
     */
    private MultipartHttpServletRequest newMultipartRequest( String strJson, String strAction, Map<String, String [ ]> mapParameters ) throws IOException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        _user = new AdminUser( );
        _user.setRoles( Map.of( ROLE_FORMS_MANAGER, new RBACRole( ROLE_FORMS_MANAGER, ROLE_FORMS_MANAGER ) ) );
        AdminUserUtils.registerAdminUserWithRight( request, _user, ModifyEntryJspBean.RIGHT_MANAGE_FORMS );
        request.setAttribute( ATTRIBUTE_RESPONSE, new MockHttpServletResponse( ) );
        mapParameters.forEach( ( strName, tabValues ) -> request.addParameter( strName, tabValues [0] ) );

        _file = File.createTempFile( "forms-import", ".json" );
        Files.writeString( _file.toPath( ), strJson, StandardCharsets.UTF_8 );
        MultipartItem item = new TemporaryFileMultipartItem( _file, "form.json", "application/json", PARAMETER_JSON_FILE );
        Map<String, List<MultipartItem>> mapFiles = new HashMap<>( );
        mapFiles.put( PARAMETER_JSON_FILE, List.of( item ) );
        Map<String, String [ ]> mapAllParameters = new HashMap<>( mapParameters );
        mapAllParameters.put( SecurityTokenService.PARAMETER_TOKEN, new String [ ] {
                _securityTokenService.getToken( request, strAction )
        } );
        return new MultipartHttpServletRequest( request, mapFiles, mapAllParameters );
    }
}
