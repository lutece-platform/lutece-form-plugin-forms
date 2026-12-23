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
package fr.paris.lutece.plugins.forms.business.form.column.querypart.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import org.apache.lucene.document.Document;
import org.apache.lucene.document.Field;
import org.apache.lucene.document.StringField;
import org.junit.jupiter.api.Test;

import fr.paris.lutece.plugins.forms.business.form.column.FormColumnCell;
import fr.paris.lutece.plugins.forms.business.form.column.impl.FormColumnEntry;
import fr.paris.lutece.plugins.forms.business.form.search.FormResponseSearchItem;
import fr.paris.lutece.plugins.forms.util.LuceneUtils;
import fr.paris.lutece.test.LuteceTestCase;

/**
 * The cell of a column bound to a question of a repeatable group lists the values in iteration order
 */
public class FormColumnEntryQueryPartTest extends LuteceTestCase
{
    private static final String CODE_LAST_NAME = "question_31";
    private static final String CODE_FIRST_NAME = "question_32";

    /**
     * Two columns of the same group: the same position belongs to the same iteration
     */
    @Test
    public void testCellValuesInIterationOrder( )
    {
        List<String> listLastNames = Arrays.asList( "Lambert", "Nguyen", "Moreau", "Fabre" );
        List<String> listFirstNames = Arrays.asList( "Paul", "Inès", "Hugo", "Chloé" );

        Document document = new Document( );
        for ( int nIteration = 0; nIteration < listLastNames.size( ); nIteration++ )
        {
            document.add( new StringField( LuceneUtils.createLuceneEntryKey( CODE_LAST_NAME, nIteration ), listLastNames.get( nIteration ), Field.Store.YES ) );
            document.add( new StringField( LuceneUtils.createLuceneEntryKey( CODE_FIRST_NAME, nIteration ), listFirstNames.get( nIteration ), Field.Store.YES ) );
        }
        FormResponseSearchItem item = new FormResponseSearchItem( document );

        assertEquals( listLastNames, cellValues( CODE_LAST_NAME, item ) );
        assertEquals( listFirstNames, cellValues( CODE_FIRST_NAME, item ) );
    }

    /**
     * Iteration 10 comes after iteration 9, not after iteration 1
     */
    @Test
    public void testCellValuesInNumericIterationOrder( )
    {
        List<String> listExpected = new ArrayList<>( );
        Document document = new Document( );
        for ( int nIteration = 11; nIteration >= 0; nIteration-- )
        {
            document.add( new StringField( LuceneUtils.createLuceneEntryKey( CODE_LAST_NAME, nIteration ), "v" + nIteration, Field.Store.YES ) );
        }
        for ( int nIteration = 0; nIteration <= 11; nIteration++ )
        {
            listExpected.add( "v" + nIteration );
        }

        assertEquals( listExpected, cellValues( CODE_LAST_NAME, new FormResponseSearchItem( document ) ) );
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
