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
package fr.paris.lutece.plugins.forms.service;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import fr.paris.lutece.plugins.forms.business.Form;
import fr.paris.lutece.plugins.forms.business.FormHome;
import fr.paris.lutece.plugins.forms.business.FormResponse;
import fr.paris.lutece.plugins.forms.business.FormResponseHome;
import fr.paris.lutece.plugins.forms.business.FormResponseStep;
import fr.paris.lutece.plugins.forms.exception.FormResponseAlreadySubmittedException;
import fr.paris.lutece.plugins.forms.exception.MaxFormResponseException;
import fr.paris.lutece.test.LuteceTestCase;
import fr.paris.lutece.util.sql.TransactionManager;
import jakarta.inject.Inject;

/**
 * Drafts: quota at submission, and a draft submitted meanwhile from another session
 */
public class FormServiceDraftTest extends LuteceTestCase
{
    @Inject
    private FormService _formService;
    private Form _form;

    @BeforeEach
    protected void createForm( )
    {
        _form = new Form( );
        _form.setTitle( "FormServiceDraftTest" );
        _form.setBreadcrumbName( "forms.horizontalBreadcrumb" );
        FormHome.create( _form );
    }

    @AfterEach
    protected void removeForm( )
    {
        FormResponseHome.removeByForm( _form.getId( ) );
        FormHome.remove( _form.getId( ) );
    }

    /**
     * A draft saved before the maximum number of responses was reached cannot be submitted afterwards
     */
    @Test
    public void testDraftSubmittedAfterTheQuotaIsReached( )
    {
        FormResponse draft = createResponse( true );

        _form.setMaxNumberResponse( 1 );
        createResponse( false );

        assertThrows( MaxFormResponseException.class, ( ) -> _formService.saveForm( _form, draft ) );
        assertTrue( FormResponseHome.loadById( draft.getId( ) ).isFromSave( ) );
    }

    /**
     * A draft loaded in a session and submitted from another session is neither turned back into a draft, nor submitted again, nor removed
     */
    @Test
    public void testDraftSubmittedFromAnotherSession( )
    {
        FormResponse draftOfSessionB = createResponse( true );

        // Session A submits the draft
        FormResponse responseOfSessionA = FormResponseHome.loadById( draftOfSessionB.getId( ) );
        responseOfSessionA.setFromSave( false );
        FormResponseHome.update( responseOfSessionA );

        assertThrows( FormResponseAlreadySubmittedException.class, ( ) -> _formService.saveFormForBackup( draftOfSessionB ) );
        assertThrows( FormResponseAlreadySubmittedException.class, ( ) -> _formService.saveForm( _form, draftOfSessionB ) );
        _formService.removeFormBackup( draftOfSessionB );

        FormResponse stored = FormResponseHome.loadById( draftOfSessionB.getId( ) );
        assertNotNull( stored );
        assertFalse( stored.isFromSave( ) );
    }

    /**
     * A draft that is still a draft is removed by a reset
     */
    @Test
    public void testResetDraft( )
    {
        FormResponse draft = createResponse( true );

        _formService.removeFormBackup( draft );

        assertNull( FormResponseHome.loadById( draft.getId( ) ) );
    }

    /**
     * A response kept in the session is sent again after a failure: it must be created, not taken for a response already saved
     */
    @Test
    public void testResponseSentAgainAfterAFailure( )
    {
        FailingOnceResponse formResponse = new FailingOnceResponse( );
        formResponse.setFormId( _form.getId( ) );
        formResponse.setGuid( "guid" );
        formResponse.setSteps( new ArrayList<>( ) );

        assertThrows( IllegalStateException.class, ( ) -> _formService.saveForm( _form, formResponse ) );
        assertEquals( 0, formResponse.getId( ) );

        _formService.saveForm( _form, formResponse );
        assertNotNull( FormResponseHome.loadById( formResponse.getId( ) ) );
    }

    /**
     * After a failure, a draft is still a draft in the session as in the database, so that the quota is checked when it is sent again
     */
    @Test
    public void testDraftSentAgainAfterAFailure( )
    {
        FormResponse draft = createResponse( true );
        FailingOnceResponse formResponse = new FailingOnceResponse( );
        formResponse.setId( draft.getId( ) );
        formResponse.setFormId( _form.getId( ) );
        formResponse.setGuid( "guid" );
        formResponse.setFromSave( true );
        formResponse.setUpdateStatus( draft.getUpdateStatus( ) );
        formResponse.setSteps( new ArrayList<>( ) );

        assertThrows( IllegalStateException.class, ( ) -> _formService.saveForm( _form, formResponse ) );
        assertTrue( formResponse.isFromSave( ) );
        assertTrue( FormResponseHome.loadById( draft.getId( ) ).isFromSave( ) );

        _form.setMaxNumberResponse( 1 );
        createResponse( false );
        assertThrows( MaxFormResponseException.class, ( ) -> _formService.saveForm( _form, formResponse ) );
    }

    /**
     * A new draft that is not saved can be saved again, then submitted
     */
    @Test
    public void testNewDraftSavedAgainAfterAFailure( )
    {
        // saveForm reads the steps two times before their save, the save of a draft only once
        FailingOnceResponse formResponse = new FailingOnceResponse( );
        formResponse.setFormId( _form.getId( ) );
        formResponse.setGuid( "guid" );
        formResponse.setSteps( new ArrayList<>( ) );
        formResponse.getSteps( );

        assertThrows( IllegalStateException.class, ( ) -> _formService.saveFormForBackup( formResponse ) );
        assertEquals( 0, formResponse.getId( ) );
        assertNull( TransactionManager.getCurrentTransaction( FormsPlugin.getPlugin( ) ) );

        _formService.saveFormForBackup( formResponse );
        assertTrue( FormResponseHome.loadById( formResponse.getId( ) ).isFromSave( ) );
        _formService.saveForm( _form, formResponse );
        assertFalse( FormResponseHome.loadById( formResponse.getId( ) ).isFromSave( ) );
    }

    /**
     * The same object is saved as a draft two times, then submitted, as in a session of the back office
     */
    @Test
    public void testNewDraftSavedTwiceThenSubmitted( )
    {
        FormResponse formResponse = new FormResponse( );
        formResponse.setFormId( _form.getId( ) );
        formResponse.setGuid( "guid" );
        formResponse.setSteps( new ArrayList<>( ) );

        _formService.saveFormForBackup( formResponse );
        _formService.saveFormForBackup( formResponse );
        assertTrue( FormResponseHome.loadById( formResponse.getId( ) ).isFromSave( ) );

        _formService.saveForm( _form, formResponse );
        assertFalse( FormResponseHome.loadById( formResponse.getId( ) ).isFromSave( ) );
    }

    /** Fails once, when its steps are saved after the response itself */
    private static class FailingOnceResponse extends FormResponse
    {
        private static final long serialVersionUID = 1L;
        private int _nCalls;

        @Override
        public List<FormResponseStep> getSteps( )
        {
            if ( ++_nCalls == 3 )
            {
                throw new IllegalStateException( "test" );
            }
            return super.getSteps( );
        }
    }

    private FormResponse createResponse( boolean bDraft )
    {
        FormResponse formResponse = new FormResponse( );
        formResponse.setFormId( _form.getId( ) );
        formResponse.setGuid( "guid" );
        formResponse.setFromSave( bDraft );
        formResponse.setSteps( new ArrayList<>( ) );
        FormResponseHome.create( formResponse );
        return formResponse;
    }
}
