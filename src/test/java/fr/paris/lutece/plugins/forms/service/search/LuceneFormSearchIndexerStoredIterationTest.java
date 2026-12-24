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
package fr.paris.lutece.plugins.forms.service.search;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.apache.lucene.document.Document;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import fr.paris.lutece.plugins.forms.business.Form;
import fr.paris.lutece.plugins.forms.business.FormHome;
import fr.paris.lutece.plugins.forms.business.FormQuestionResponse;
import fr.paris.lutece.plugins.forms.business.FormQuestionResponseHome;
import fr.paris.lutece.plugins.forms.business.FormResponse;
import fr.paris.lutece.plugins.forms.business.FormResponseHome;
import fr.paris.lutece.plugins.forms.business.FormResponseStep;
import fr.paris.lutece.plugins.forms.business.FormResponseStepHome;
import fr.paris.lutece.plugins.forms.business.Question;
import fr.paris.lutece.plugins.forms.business.QuestionHome;
import fr.paris.lutece.plugins.forms.business.Step;
import fr.paris.lutece.plugins.forms.business.StepHome;
import fr.paris.lutece.plugins.forms.util.LuceneUtils;
import fr.paris.lutece.plugins.genericattributes.business.Entry;
import fr.paris.lutece.plugins.genericattributes.business.EntryHome;
import fr.paris.lutece.plugins.genericattributes.business.EntryType;
import fr.paris.lutece.plugins.genericattributes.business.Response;
import fr.paris.lutece.test.LuteceTestCase;

/**
 * A response read for the index keeps the iteration of each of its questions: the empty iteration of a repeatable group keeps its place in the
 * multiview (LUT-36220, seen on the e2e bench: the question of the cache replaced the one of the response and every iteration became 0)
 */
public class LuceneFormSearchIndexerStoredIterationTest extends LuteceTestCase
{
    private final String _strCode = "stored_iteration_" + UUID.randomUUID( ).toString( ).substring( 0, 8 );
    private final List<Runnable> _listCleanUp = new ArrayList<>( );

    @AfterEach
    public void cleanUp( )
    {
        for ( int i = _listCleanUp.size( ) - 1; i >= 0; i-- )
        {
            _listCleanUp.get( i ).run( );
        }
    }

    @Test
    public void testEmptyIterationOfAStoredResponseIsMarked( )
    {
        Form form = new Form( );
        form.setTitle( "LuceneFormSearchIndexerStoredIterationTest" );
        form.setBreadcrumbName( "forms.horizontalBreadcrumb" );
        FormHome.create( form );
        _listCleanUp.add( ( ) -> FormHome.remove( form.getId( ) ) );

        Step step = new Step( );
        step.setTitle( "Step" );
        step.setDescription( "" );
        step.setIdForm( form.getId( ) );
        step.setInitial( true );
        StepHome.create( step );
        _listCleanUp.add( ( ) -> StepHome.remove( step.getId( ) ) );

        Entry entry = new Entry( );
        EntryType entryType = new EntryType( );
        entryType.setIdType( 1 );
        entry.setEntryType( entryType );
        entry.setResourceType( Form.RESOURCE_TYPE );
        entry.setIdResource( form.getId( ) );
        entry.setCode( _strCode );
        EntryHome.create( entry );
        _listCleanUp.add( ( ) -> EntryHome.remove( entry.getIdEntry( ) ) );

        Question question = new Question( );
        question.setTitle( "Phone" );
        question.setColumnTitle( "Phone" );
        question.setDescription( "" );
        question.setCode( _strCode );
        question.setIdEntry( entry.getIdEntry( ) );
        question.setIdStep( step.getId( ) );
        QuestionHome.create( question );
        _listCleanUp.add( ( ) -> QuestionHome.remove( question.getId( ) ) );

        FormResponse formResponse = new FormResponse( );
        formResponse.setFormId( form.getId( ) );
        formResponse.setGuid( UUID.randomUUID( ).toString( ) );
        formResponse.setDateCreation( Timestamp.valueOf( LocalDateTime.now( ) ) );
        formResponse.setUpdate( Timestamp.valueOf( LocalDateTime.now( ) ) );
        FormResponseHome.create( formResponse );
        _listCleanUp.add( ( ) -> FormResponseHome.remove( formResponse.getId( ) ) );

        FormResponseStep formResponseStep = new FormResponseStep( );
        formResponseStep.setFormResponseId( formResponse.getId( ) );
        formResponseStep.setStep( step );
        FormResponseStepHome.create( formResponseStep );
        _listCleanUp.add( ( ) -> FormResponseStepHome.remove( formResponseStep.getId( ) ) );

        // 0601, empty (the field left untouched in the front office stores an empty value), 0603
        String [ ] values = {
                "0601", "", "0603"
        };
        for ( int nIteration = 0; nIteration < values.length; nIteration++ )
        {
            Question questionIteration = new Question( question );
            questionIteration.setIterationNumber( nIteration );
            Response response = new Response( );
            response.setEntry( entry );
            response.setIterationNumber( nIteration );
            response.setResponseValue( values [nIteration] );
            FormQuestionResponse formQuestionResponse = new FormQuestionResponse( );
            formQuestionResponse.setIdFormResponse( formResponse.getId( ) );
            formQuestionResponse.setIdStep( step.getId( ) );
            formQuestionResponse.setQuestion( questionIteration );
            formQuestionResponse.setEntryResponse( new ArrayList<>( List.of( response ) ) );
            FormQuestionResponseHome.create( formQuestionResponse );
            _listCleanUp.add( ( ) -> FormQuestionResponseHome.remove( formQuestionResponse ) );
        }
        // the question is in the cache, as on a running site
        QuestionHome.findByPrimaryKey( question.getId( ) );

        FormResponse formResponseForIndex = FormResponseHome.findByPrimaryKeyForIndex( formResponse.getId( ) );

        Set<Integer> setIterations = new HashSet<>( );
        formResponseForIndex.getSteps( ).forEach( s -> s.getQuestions( ).forEach( fqr -> setIterations.add( fqr.getQuestion( ).getIterationNumber( ) ) ) );
        assertEquals( Set.of( 0, 1, 2 ), setIterations );

        Document document = new Document( );
        LuceneFormSearchIndexer.addEmptyIterations( document, formResponseForIndex, new HashSet<>( ) );
        assertNotNull( document.getField( LuceneUtils.createLuceneEntryKey( _strCode, 1 ) ) );
        assertEquals( "", document.get( LuceneUtils.createLuceneEntryKey( _strCode, 1 ) ) );
        // the cache is not changed by the reading
        assertEquals( 0, QuestionHome.findByPrimaryKey( question.getId( ) ).getIterationNumber( ) );
    }
}
