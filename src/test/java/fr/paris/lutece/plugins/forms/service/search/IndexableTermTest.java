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
package fr.paris.lutece.plugins.forms.service.search;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;

import org.apache.lucene.analysis.standard.StandardAnalyzer;
import org.apache.lucene.document.Document;
import org.apache.lucene.document.Field;
import org.apache.lucene.document.StringField;
import org.apache.lucene.index.IndexWriter;
import org.apache.lucene.index.IndexWriterConfig;
import org.apache.lucene.store.ByteBuffersDirectory;
import org.junit.jupiter.api.Test;

/**
 * A response value of any length can be indexed: a value longer than a Lucene term is cut, so it no longer makes the indexing of a batch of
 * responses fail
 */
public class IndexableTermTest
{
    @Test
    public void testShortValuesUnchanged( )
    {
        assertNull( LuceneFormSearchIndexer.indexableTerm( null ) );
        assertEquals( "", LuceneFormSearchIndexer.indexableTerm( "" ) );
        assertEquals( "Paris", LuceneFormSearchIndexer.indexableTerm( "Paris" ) );
        String strLimit = "a".repeat( IndexWriter.MAX_TERM_LENGTH );
        assertEquals( strLimit, LuceneFormSearchIndexer.indexableTerm( strLimit ) );
    }

    @Test
    public void testLongValuesCut( )
    {
        assertEquals( IndexWriter.MAX_TERM_LENGTH, LuceneFormSearchIndexer.indexableTerm( "a".repeat( 40_000 ) ).length( ) );

        String strAccents = LuceneFormSearchIndexer.indexableTerm( "é".repeat( 20_000 ) );
        assertTrue( strAccents.getBytes( StandardCharsets.UTF_8 ).length <= IndexWriter.MAX_TERM_LENGTH );
        assertEquals( IndexWriter.MAX_TERM_LENGTH / 2, strAccents.length( ) );

        // a character outside the BMP (two chars, four bytes) is never split
        String strEmoji = LuceneFormSearchIndexer.indexableTerm( "😀".repeat( 9_000 ) );
        assertTrue( strEmoji.getBytes( StandardCharsets.UTF_8 ).length <= IndexWriter.MAX_TERM_LENGTH );
        assertEquals( 0, strEmoji.length( ) % 2 );
        assertTrue( Character.isHighSurrogate( strEmoji.charAt( strEmoji.length( ) - 2 ) ) );
    }

    @Test
    public void testCutValueIsAccepted( ) throws Exception
    {
        try ( ByteBuffersDirectory directory = new ByteBuffersDirectory( );
                IndexWriter writer = new IndexWriter( directory, new IndexWriterConfig( new StandardAnalyzer( ) ) ) )
        {
            Document doc = new Document( );
            doc.add( new StringField( "value", LuceneFormSearchIndexer.indexableTerm( "x".repeat( 50_000 ) ), Field.Store.YES ) );
            writer.addDocument( doc );
            writer.commit( );
            assertEquals( 1, writer.getDocStats( ).numDocs );
        }
    }
}
