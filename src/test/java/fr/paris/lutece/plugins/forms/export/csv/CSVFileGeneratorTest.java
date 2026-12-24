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
package fr.paris.lutece.plugins.forms.export.csv;

import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import fr.paris.lutece.plugins.forms.business.Form;
import fr.paris.lutece.plugins.forms.business.FormHome;
import fr.paris.lutece.plugins.forms.business.FormResponse;
import fr.paris.lutece.plugins.forms.business.FormResponseHome;
import fr.paris.lutece.plugins.forms.business.form.FormResponseItem;
import fr.paris.lutece.test.LuteceTestCase;

/**
 * The CSV export of the multiview gives a file with a header and one line per response; an error during the export makes the generation fail
 * (it is given to the file generator) instead of giving a truncated file shown as generated (LUT-36388)
 */
public class CSVFileGeneratorTest extends LuteceTestCase
{
    private final List<Integer> _listIdForm = new ArrayList<>( );
    private final List<Path> _listFiles = new ArrayList<>( );

    @AfterEach
    public void cleanUp( ) throws IOException
    {
        _listIdForm.forEach( FormHome::remove );
        for ( Path file : _listFiles )
        {
            Files.deleteIfExists( file );
        }
    }

    /**
     * A generator of the export of the given responses, instead of the responses of the multiview searched in the index
     */
    private static CSVFileGenerator generator( List<FormResponseItem> listItems, RuntimeException exception )
    {
        return new CSVFileGenerator( "CSVFileGeneratorTest " + UUID.randomUUID( ), null, new ArrayList<>( ), new ArrayList<>( ), null, "test" )
        {
            @Override
            List<FormResponseItem> searchFormResponseItems( )
            {
                if ( exception != null )
                {
                    throw exception;
                }
                return listItems;
            }
        };
    }

    @Test
    public void testOneLinePerResponse( ) throws IOException
    {
        Form form = new Form( );
        form.setTitle( "CSVFileGeneratorTest" );
        form.setBreadcrumbName( "forms.horizontalBreadcrumb" );
        FormHome.create( form );
        _listIdForm.add( form.getId( ) );

        List<FormResponseItem> listItems = new ArrayList<>( );
        for ( int i = 0; i < 3; i++ )
        {
            FormResponse formResponse = new FormResponse( );
            formResponse.setFormId( form.getId( ) );
            formResponse.setGuid( UUID.randomUUID( ).toString( ) );
            formResponse.setDateCreation( Timestamp.valueOf( LocalDateTime.now( ) ) );
            formResponse.setUpdate( Timestamp.valueOf( LocalDateTime.now( ) ) );
            FormResponseHome.create( formResponse );
            FormResponseItem item = new FormResponseItem( );
            item.setIdFormResponse( formResponse.getId( ) );
            listItems.add( item );
        }

        Path file = generator( listItems, null ).generateFile( );
        _listFiles.add( file );

        List<String> listLines = Files.readAllLines( file, StandardCharsets.UTF_8 );
        // header and one line per response
        assertEquals( 4, listLines.size( ) );
        assertTrue( listLines.get( 0 ).startsWith( CSVFileGenerator.UTF8_BOM ) );
    }

    @Test
    public void testErrorFailsTheGeneration( )
    {
        CSVFileGenerator generator = generator( null, new IllegalStateException( "search failure" ) );

        assertThrows( IOException.class, generator::generateFile );
    }
}
