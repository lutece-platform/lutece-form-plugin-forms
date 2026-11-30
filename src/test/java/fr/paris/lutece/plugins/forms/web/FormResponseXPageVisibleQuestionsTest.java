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
package fr.paris.lutece.plugins.forms.web;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import fr.paris.lutece.plugins.forms.business.FormQuestionResponse;
import fr.paris.lutece.plugins.forms.business.FormResponse;
import fr.paris.lutece.plugins.forms.business.FormResponseStep;
import fr.paris.lutece.plugins.forms.business.Question;
import fr.paris.lutece.plugins.genericattributes.business.Entry;
import fr.paris.lutece.plugins.genericattributes.business.Field;
import fr.paris.lutece.plugins.genericattributes.service.entrytype.IEntryTypeService;
import fr.paris.lutece.test.LuteceTestCase;

/**
 * A published form response shows only its published questions to a user who is not its owner; its owner sees every question
 */
public class FormResponseXPageVisibleQuestionsTest extends LuteceTestCase
{
    private static FormQuestionResponse question( int nId, boolean bPublished )
    {
        Entry entry = new Entry( );
        entry.setIdEntry( nId );
        Field published = new Field( );
        published.setCode( IEntryTypeService.FIELD_PUBLISHED );
        published.setValue( String.valueOf( bPublished ) );
        entry.setFields( new ArrayList<>( List.of( published ) ) );
        Question question = new Question( );
        question.setId( nId );
        question.setEntry( entry );
        FormQuestionResponse fqr = new FormQuestionResponse( );
        fqr.setQuestion( question );
        return fqr;
    }

    private static FormResponse response( )
    {
        FormResponseStep step = new FormResponseStep( );
        step.setQuestions( new ArrayList<>( List.of( question( 1, true ), question( 2, false ) ) ) );
        FormResponse formResponse = new FormResponse( );
        formResponse.setPublished( true );
        formResponse.setSteps( new ArrayList<>( List.of( step ) ) );
        return formResponse;
    }

    private static List<Integer> ids( FormResponse formResponse )
    {
        return formResponse.getSteps( ).get( 0 ).getQuestions( ).stream( ).map( fqr -> fqr.getQuestion( ).getId( ) ).toList( );
    }

    @Test
    public void testOtherUserSeesPublishedQuestionsOnly( )
    {
        FormResponse formResponse = response( );
        FormResponseXPage.keepVisibleQuestions( formResponse, false );
        assertEquals( List.of( 1 ), ids( formResponse ) );
    }

    @Test
    public void testOwnerSeesEveryQuestion( )
    {
        FormResponse formResponse = response( );
        FormResponseXPage.keepVisibleQuestions( formResponse, true );
        assertEquals( List.of( 1, 2 ), ids( formResponse ) );
    }
}
