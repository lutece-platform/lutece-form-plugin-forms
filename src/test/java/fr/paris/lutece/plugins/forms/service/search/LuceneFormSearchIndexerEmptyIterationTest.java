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

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.apache.lucene.document.Document;
import org.apache.lucene.document.Field;
import org.apache.lucene.document.StoredField;
import org.apache.lucene.document.StringField;
import org.apache.lucene.index.DocValuesType;
import org.apache.lucene.index.IndexOptions;
import org.apache.lucene.index.IndexableField;
import org.junit.jupiter.api.Test;

import fr.paris.lutece.plugins.forms.business.FormQuestionResponse;
import fr.paris.lutece.plugins.forms.business.FormResponse;
import fr.paris.lutece.plugins.forms.business.FormResponseStep;
import fr.paris.lutece.plugins.forms.business.Question;
import fr.paris.lutece.plugins.forms.business.form.column.FormColumnCell;
import fr.paris.lutece.plugins.forms.business.form.column.impl.FormColumnEntry;
import fr.paris.lutece.plugins.forms.business.form.column.impl.FormColumnEntryCartography;
import fr.paris.lutece.plugins.forms.business.form.column.impl.FormColumnEntryGeolocation;
import fr.paris.lutece.plugins.forms.business.form.column.querypart.impl.FormColumnEntryCartographyQueryPart;
import fr.paris.lutece.plugins.forms.business.form.column.querypart.impl.FormColumnEntryGeolocationQueryPart;
import fr.paris.lutece.plugins.forms.business.form.column.querypart.impl.FormColumnEntryQueryPart;
import fr.paris.lutece.plugins.forms.business.form.search.FormResponseSearchItem;
import fr.paris.lutece.plugins.forms.util.LuceneUtils;
import fr.paris.lutece.plugins.genericattributes.business.Response;
import fr.paris.lutece.test.LuteceTestCase;

/**
 * An iteration of a repeatable group left empty keeps its place in the multiview cells (LUT-36220)
 */
public class LuceneFormSearchIndexerEmptyIterationTest extends LuteceTestCase
{
    private static final String CODE_NAME = "question_41";
    private static final String CODE_PHONE = "question_42";
    private static final String CODE_COMMENT = "question_43";

    /**
     * (Lambert, 0601), (Nguyen, empty), (Moreau, 0603): the Phone column reads 0601, empty, 0603, aligned on the Name column
     */
    @Test
    public void testEmptyIterationKeepsItsPlace( )
    {
        String [ ] [ ] iterations = { { "Lambert", "0601" }, { "Nguyen", "" }, { "Moreau", "0603" } };
        List<FormQuestionResponse> listQuestions = new ArrayList<>( );
        Document document = new Document( );
        Set<String> setFieldNameUsed = new HashSet<>( );
        for ( int nIteration = 0; nIteration < iterations.length; nIteration++ )
        {
            listQuestions.add( questionResponse( CODE_NAME, nIteration, iterations [nIteration] [0] ) );
            listQuestions.add( questionResponse( CODE_PHONE, nIteration, iterations [nIteration] [1] ) );
            // what the indexer writes for a value: nothing for an empty one
            for ( int nColumn = 0; nColumn < 2; nColumn++ )
            {
                if ( !iterations [nIteration] [nColumn].isEmpty( ) )
                {
                    String strName = LuceneUtils.createLuceneEntryKey( nColumn == 0 ? CODE_NAME : CODE_PHONE, nIteration );
                    document.add( new StringField( strName, iterations [nIteration] [nColumn], Field.Store.YES ) );
                    setFieldNameUsed.add( strName );
                }
            }
        }

        LuceneFormSearchIndexer.addEmptyIterations( document, formResponse( listQuestions ), setFieldNameUsed );

        IndexableField field = document.getField( LuceneUtils.createLuceneEntryKey( CODE_PHONE, 1 ) );
        assertEquals( "", field.stringValue( ), "the empty iteration is stored with an empty value" );
        assertEquals( IndexOptions.NONE, field.fieldType( ).indexOptions( ), "stored only: not indexed" );
        assertEquals( DocValuesType.NONE, field.fieldType( ).docValuesType( ), "stored only: no doc values, so no sort" );
        assertEquals( 1, document.getFields( LuceneUtils.createLuceneEntryKey( CODE_NAME, 1 ) ).length, "a filled value is not doubled" );

        FormResponseSearchItem item = new FormResponseSearchItem( document );
        assertEquals( Arrays.asList( "Lambert", "Nguyen", "Moreau" ), cellValues( CODE_NAME, item ) );
        assertEquals( Arrays.asList( "0601", "", "0603" ), cellValues( CODE_PHONE, item ) );
    }

    /**
     * A question outside a repeatable group (one iteration) left empty gets nothing: its cell stays empty, as before
     */
    @Test
    public void testSingleIterationLeftEmptyGetsNothing( )
    {
        Document document = new Document( );
        LuceneFormSearchIndexer.addEmptyIterations( document,
                formResponse( Arrays.asList( questionResponse( CODE_COMMENT, 0, "" ), questionResponse( CODE_NAME, 0, "Lambert" ) ) ), new HashSet<>( ) );

        assertEquals( 0, document.getFields( ).size( ) );
    }

    /**
     * A question with no response object at all in an iteration also keeps its place
     */
    @Test
    public void testIterationWithoutResponseObject( )
    {
        FormQuestionResponse noResponse = questionResponse( CODE_PHONE, 1, "" );
        noResponse.setEntryResponse( new ArrayList<>( ) );
        Document document = new Document( );
        LuceneFormSearchIndexer.addEmptyIterations( document,
                formResponse( Arrays.asList( questionResponse( CODE_PHONE, 0, "0601" ), noResponse, questionResponse( CODE_PHONE, 2, "0603" ) ) ),
                new HashSet<>( Arrays.asList( LuceneUtils.createLuceneEntryKey( CODE_PHONE, 0 ), LuceneUtils.createLuceneEntryKey( CODE_PHONE, 2 ) ) ) );

        assertEquals( 1, document.getFields( ).size( ) );
        assertEquals( LuceneUtils.createLuceneEntryKey( CODE_PHONE, 1 ), document.getFields( ).get( 0 ).name( ) );
    }

    /**
     * The geolocation and cartography columns read the end of a field name as a field id: an empty iteration, which has no field, is
     * skipped and not read as one
     */
    @Test
    public void testEmptyIterationInGeolocationAndCartographyColumns( )
    {
        Document document = new Document( );
        document.add( new StoredField( LuceneUtils.createLuceneEntryKey( CODE_PHONE, 1 ), "" ) );
        FormResponseSearchItem item = new FormResponseSearchItem( document );

        FormColumnEntryGeolocationQueryPart geolocation = new FormColumnEntryGeolocationQueryPart( );
        geolocation.setFormColumn( new FormColumnEntryGeolocation( 1, "title", Arrays.asList( CODE_PHONE ) ) );
        assertEquals( 0, geolocation.getFormColumnCell( item ).getFormColumnCellValues( ).size( ) );

        FormColumnEntryCartographyQueryPart cartography = new FormColumnEntryCartographyQueryPart( );
        cartography.setFormColumn( new FormColumnEntryCartography( 1, "title", Arrays.asList( CODE_PHONE ) ) );
        assertEquals( 0, cartography.getFormColumnCell( item ).getFormColumnCellValues( ).size( ) );
    }

    private static FormQuestionResponse questionResponse( String strCode, int nIteration, String strValue )
    {
        Question question = new Question( );
        question.setCode( strCode );
        question.setIterationNumber( nIteration );
        Response response = new Response( );
        response.setResponseValue( strValue );
        FormQuestionResponse formQuestionResponse = new FormQuestionResponse( );
        formQuestionResponse.setQuestion( question );
        formQuestionResponse.setEntryResponse( new ArrayList<>( Arrays.asList( response ) ) );
        return formQuestionResponse;
    }

    private static FormResponse formResponse( List<FormQuestionResponse> listQuestions )
    {
        FormResponseStep step = new FormResponseStep( );
        step.setQuestions( listQuestions );
        FormResponse formResponse = new FormResponse( );
        formResponse.setSteps( Arrays.asList( step ) );
        return formResponse;
    }

    private static List<Object> cellValues( String strCode, FormResponseSearchItem item )
    {
        FormColumnEntryQueryPart queryPart = new FormColumnEntryQueryPart( );
        queryPart.setFormColumn( new FormColumnEntry( 1, "title", Arrays.asList( strCode ) ) );
        FormColumnCell cell = queryPart.getFormColumnCell( item );
        List<Object> listValues = new ArrayList<>( );
        for ( Map.Entry<String, Object> entry : cell.getFormColumnCellValues( ).entrySet( ) )
        {
            listValues.add( entry.getValue( ) );
        }
        return listValues;
    }
}
