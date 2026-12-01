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

import java.sql.Timestamp;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import fr.paris.lutece.plugins.forms.business.Form;
import fr.paris.lutece.plugins.forms.business.FormHome;
import fr.paris.lutece.plugins.forms.business.FormResponseHome;
import fr.paris.lutece.plugins.forms.business.Step;
import fr.paris.lutece.plugins.forms.business.StepHome;
import fr.paris.lutece.portal.service.security.SecurityTokenService;
import fr.paris.lutece.portal.web.LocalVariables;
import fr.paris.lutece.test.LuteceTestCase;
import fr.paris.lutece.test.mocks.MockHttpServletRequest;
import fr.paris.lutece.test.mocks.MockHttpServletResponse;
import jakarta.enterprise.inject.spi.CDI;

/**
 * The validation of the summary saves only the response whose summary was displayed: a response started again since (link with init=true, other
 * form), or never summarized, is not saved
 */
public class FormXPageSummarySaveTest extends LuteceTestCase
{
    private Form _form;
    private Step _step;
    private FormXPage _xpage;

    @BeforeEach
    public void createForm( )
    {
        Form form = new Form( );
        form.setTitle( "FormXPageSummarySaveTest" );
        form.setAvailabilityStartDate( new Timestamp( System.currentTimeMillis( ) - 86_400_000L ) );
        form.setBreadcrumbName( "forms.horizontalBreadcrumb" );
        _form = FormHome.create( form );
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
        FormHome.remove( _form.getId( ) );
        LocalVariables.setLocal( null, null, null );
    }

    /**
     * The summary validation posted for a response whose summary was never displayed saves nothing
     */
    @Test
    public void testNotSavedWithoutSummary( ) throws Exception
    {
        _xpage.getStepView( request( "GET", true ) );

        call( ( ) -> _xpage.doSaveFormResponseSummary( request( "POST", false ) ) );

        assertEquals( 0, FormHome.getNumberOfResponseForms( _form.getId( ) ) );
    }

    /**
     * A response started again after its summary was displayed (link with init=true) is not saved by the summary left open
     */
    @Test
    public void testNotSavedWhenStartedAgainAfterTheSummary( ) throws Exception
    {
        _xpage.getStepView( request( "GET", true ) );
        call( ( ) -> _xpage.doFormResponseSummary( request( "POST", false ) ) );
        _xpage.getStepView( request( "GET", true ) );

        call( ( ) -> _xpage.doSaveFormResponseSummary( request( "POST", false ) ) );

        assertEquals( 0, FormHome.getNumberOfResponseForms( _form.getId( ) ) );
    }

    /**
     * Control: the response whose summary was displayed is saved
     */
    @Test
    public void testSavedAfterItsSummary( ) throws Exception
    {
        _xpage.getStepView( request( "GET", true ) );
        call( ( ) -> _xpage.doFormResponseSummary( request( "POST", false ) ) );

        call( ( ) -> _xpage.doSaveFormResponseSummary( request( "POST", false ) ) );

        assertEquals( 1, FormHome.getNumberOfResponseForms( _form.getId( ) ) );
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

    private interface Call
    {
        Object run( ) throws Exception;
    }

    private static void call( Call call )
    {
        try
        {
            call.run( );
        }
        catch( Exception e )
        {
            // a redirection or a site message: the outcome is read in the database
        }
    }
}
