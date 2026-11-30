/*
 * Copyright (c) 2002-2025, City of Paris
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
package fr.paris.lutece.plugins.forms.validation;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import fr.paris.lutece.plugins.forms.business.Form;
import fr.paris.lutece.plugins.forms.business.FormHome;
import fr.paris.lutece.plugins.forms.business.FormQuestionResponse;
import fr.paris.lutece.plugins.forms.business.FormQuestionResponseHome;
import fr.paris.lutece.plugins.forms.business.FormResponse;
import fr.paris.lutece.plugins.forms.business.FormResponseHome;
import fr.paris.lutece.plugins.forms.business.Question;
import fr.paris.lutece.plugins.genericattributes.business.Entry;
import fr.paris.lutece.plugins.genericattributes.business.EntryHome;
import fr.paris.lutece.plugins.genericattributes.business.EntryType;
import fr.paris.lutece.plugins.genericattributes.business.Response;
import fr.paris.lutece.test.LuteceTestCase;

/**
 * The "unique value" control searches the saved responses of the question, or of the questions of forms with the same code, in one query,
 * ignoring case; drafts, the response being saved and the entries of other plugins are left out
 */
public class UniqueValueQueryTest extends LuteceTestCase
{
    private static final String CODE = "uniquevaluequerytest_" + UUID.randomUUID( ).toString( ).substring( 0, 8 );
    private final List<Integer> _listIdForm = new ArrayList<>( );
    private final List<Integer> _listIdEntry = new ArrayList<>( );

    @AfterEach
    public void cleanUp( )
    {
        _listIdForm.forEach( nId -> FormHome.remove( nId ) );
        _listIdEntry.forEach( EntryHome::remove );
    }

    @Test
    public void testSameQuestion( )
    {
        Form form = createForm( );
        Entry entry = createEntry( form.getId( ), Form.RESOURCE_TYPE );
        FormResponse saved = createResponse( form, entry, "Alice@Example.org", false );

        assertTrue( FormQuestionResponseHome.existsSavedResponseValue( entry.getIdEntry( ), null, "alice@example.org", 0 ) );
        assertFalse( FormQuestionResponseHome.existsSavedResponseValue( entry.getIdEntry( ), null, "alice@example", 0 ) );
        // the response being saved is left out
        assertFalse( FormQuestionResponseHome.existsSavedResponseValue( entry.getIdEntry( ), null, "alice@example.org", saved.getId( ) ) );
    }

    @Test
    public void testDraftIsLeftOut( )
    {
        Form form = createForm( );
        Entry entry = createEntry( form.getId( ), Form.RESOURCE_TYPE );
        createResponse( form, entry, "draft@example.org", true );

        assertFalse( FormQuestionResponseHome.existsSavedResponseValue( entry.getIdEntry( ), null, "draft@example.org", 0 ) );
    }

    @Test
    public void testMultiFormSearchesFormsOnly( )
    {
        Form form = createForm( );
        Form other = createForm( );
        Entry entry = createEntry( form.getId( ), Form.RESOURCE_TYPE );
        Entry entryOtherForm = createEntry( other.getId( ), Form.RESOURCE_TYPE );
        Entry entryOtherPlugin = createEntry( other.getId( ), "OTHER_PLUGIN_RESOURCE" );
        createResponse( other, entryOtherForm, "bob@example.org", false );
        createResponse( other, entryOtherPlugin, "carol@example.org", false );

        // by code: the question of the other form counts, the entry of another plugin does not
        assertTrue( FormQuestionResponseHome.existsSavedResponseValue( entry.getIdEntry( ), CODE, "BOB@example.org", 0 ) );
        assertFalse( FormQuestionResponseHome.existsSavedResponseValue( entry.getIdEntry( ), CODE, "carol@example.org", 0 ) );
        // by entry: only the question itself
        assertFalse( FormQuestionResponseHome.existsSavedResponseValue( entry.getIdEntry( ), null, "bob@example.org", 0 ) );
    }

    private Form createForm( )
    {
        Form form = new Form( );
        form.setTitle( "UniqueValueQueryTest" );
        form.setBreadcrumbName( "forms.horizontalBreadcrumb" );
        FormHome.create( form );
        _listIdForm.add( form.getId( ) );

        return form;
    }

    private Entry createEntry( int nIdResource, String strResourceType )
    {
        Entry entry = new Entry( );
        EntryType entryType = new EntryType( );
        entryType.setIdType( 1 );
        entry.setEntryType( entryType );
        entry.setResourceType( strResourceType );
        entry.setIdResource( nIdResource );
        entry.setCode( CODE );
        EntryHome.create( entry );
        _listIdEntry.add( entry.getIdEntry( ) );

        return entry;
    }

    private static FormResponse createResponse( Form form, Entry entry, String strValue, boolean bDraft )
    {
        FormResponse formResponse = new FormResponse( );
        formResponse.setFormId( form.getId( ) );
        formResponse.setGuid( UUID.randomUUID( ).toString( ) );
        formResponse.setDateCreation( Timestamp.valueOf( LocalDateTime.now( ) ) );
        formResponse.setUpdate( Timestamp.valueOf( LocalDateTime.now( ) ) );
        formResponse.setFromSave( bDraft );
        FormResponseHome.create( formResponse );

        Question question = new Question( );
        question.setId( 1 );
        question.setEntry( entry );

        Response response = new Response( );
        response.setEntry( entry );
        response.setResponseValue( strValue );

        FormQuestionResponse formQuestionResponse = new FormQuestionResponse( );
        formQuestionResponse.setIdFormResponse( formResponse.getId( ) );
        formQuestionResponse.setQuestion( question );
        formQuestionResponse.setEntryResponse( List.of( response ) );
        FormQuestionResponseHome.create( formQuestionResponse );

        return formResponse;
    }
}
