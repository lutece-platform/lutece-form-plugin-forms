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
package fr.paris.lutece.plugins.forms.web;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.sql.Timestamp;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import fr.paris.lutece.plugins.forms.business.Form;
import fr.paris.lutece.plugins.forms.business.FormHome;
import fr.paris.lutece.plugins.forms.business.FormMessage;
import fr.paris.lutece.plugins.forms.business.FormMessageHome;
import fr.paris.lutece.plugins.forms.business.FormResponseHome;
import fr.paris.lutece.plugins.forms.business.Step;
import fr.paris.lutece.plugins.forms.business.StepHome;
import fr.paris.lutece.plugins.forms.util.FormsConstants;
import fr.paris.lutece.portal.service.i18n.I18nService;
import fr.paris.lutece.portal.service.message.SiteMessageException;
import fr.paris.lutece.portal.service.security.SecurityTokenService;
import fr.paris.lutece.portal.web.LocalVariables;
import fr.paris.lutece.portal.web.cdi.mvc.Models;
import fr.paris.lutece.portal.web.l10n.LocaleService;
import fr.paris.lutece.portal.web.xpages.XPage;
import fr.paris.lutece.test.LuteceTestCase;
import fr.paris.lutece.test.mocks.MockHttpServletRequest;
import fr.paris.lutece.test.mocks.MockHttpServletResponse;
import jakarta.enterprise.inject.spi.CDI;

/**
 * A form without end message redirects to its step view after a save; once the maximum number of responses is reached, that view refuses the form.
 * The user who sends the last allowed response gets the default confirmation instead, the previous ones are still redirected
 */
public class FormXPageLastAllowedResponseTest extends LuteceTestCase
{
    private static final int MAX_RESPONSES = 2;

    private Form _form;
    private Step _step;
    private FormMessage _formMessage;
    private FormXPage _xpage;

    @BeforeEach
    public void createForm( )
    {
        Form form = new Form( );
        form.setTitle( "FormXPageLastAllowedResponseTest" );
        form.setAvailabilityStartDate( new Timestamp( System.currentTimeMillis( ) - 86_400_000L ) );
        form.setBreadcrumbName( "forms.horizontalBreadcrumb" );
        form.setMaxNumberResponse( MAX_RESPONSES );
        _form = FormHome.create( form );
        _formMessage = new FormMessage( );
        _formMessage.setIdForm( _form.getId( ) );
        _formMessage.setEndMessageDisplay( false );
        _formMessage.setEndMessage( "" );
        FormMessageHome.create( _formMessage );
        _step = new Step( );
        _step.setTitle( "Step" );
        _step.setDescription( "" );
        _step.setIdForm( _form.getId( ) );
        _step.setInitial( true );
        _step.setFinal( true );
        StepHome.create( _step );
        _xpage = CDI.current( ).select( FormXPage.class ).get( );
    }

    @AfterEach
    public void removeForm( )
    {
        FormResponseHome.removeByForm( _form.getId( ) );
        StepHome.remove( _step.getId( ) );
        FormMessageHome.removeByForm( _form.getId( ) );
        FormHome.remove( _form.getId( ) );
        LocalVariables.setLocal( null, null, null );
    }

    /**
     * The responses before the last allowed one are redirected to the step view; the last one gets the default confirmation, saved
     */
    @Test
    public void testLastAllowedResponseIsConfirmed( ) throws Exception
    {
        for ( int nResponse = 1; nResponse < MAX_RESPONSES; nResponse++ )
        {
            assertTrue( save( ).isSendRedirect( ), "a response before the last allowed one goes back to the step view" );
        }

        XPage last = save( );

        assertEquals( MAX_RESPONSES, FormHome.getNumberOfResponseForms( _form.getId( ) ) );
        assertFalse( last.isSendRedirect( ), "the last allowed response must not be sent to the step view, which refuses the full form" );
        // The confirmation is read in the page model: the rendered page also shows the warnings left in the request scope, shared by every call of a
        // test
        String strConfirmation = I18nService.getLocalizedString( "forms.message.form.submitted",
                LocaleService.getContextUserLocale( LocalVariables.getRequest( ) ) );
        assertEquals( strConfirmation, CDI.current( ).select( Models.class ).get( ).get( FormsConstants.MARK_INFO ),
                "the last allowed response gets the default confirmation" );
    }

    /**
     * Control: once the form is full, the step view still refuses it
     */
    @Test
    public void testStepViewRefusesTheFullForm( ) throws Exception
    {
        for ( int nResponse = 0; nResponse < MAX_RESPONSES; nResponse++ )
        {
            save( );
        }

        try
        {
            _xpage.getStepView( request( "GET", true ) );
        }
        catch( SiteMessageException e )
        {
            return;
        }
        throw new AssertionError( "the step view of a full form must answer the maximum number of responses message" );
    }

    private XPage save( ) throws Exception
    {
        _xpage.getStepView( request( "GET", true ) );
        return _xpage.doSaveFormResponse( request( "POST", false ) );
    }

    private MockHttpServletRequest request( String strMethod, boolean bInit )
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.setMethod( strMethod );
        request.addParameter( "id_form", String.valueOf( _form.getId( ) ) );
        if ( bInit )
        {
            request.addParameter( "init", "true" );
            request.addParameter( "view", "stepView" );
        }
        else
        {
            request.addParameter( SecurityTokenService.PARAMETER_TOKEN,
                    CDI.current( ).select( SecurityTokenService.class ).get( ).getToken( request, "doSaveResponse" ) );
        }
        LocalVariables.setLocal( null, request, new MockHttpServletResponse( ) );
        return request;
    }
}
