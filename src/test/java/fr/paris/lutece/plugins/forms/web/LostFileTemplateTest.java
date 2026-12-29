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

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.junit.jupiter.api.Test;

import fr.paris.lutece.plugins.genericattributes.business.Entry;
import fr.paris.lutece.plugins.genericattributes.business.Response;
import fr.paris.lutece.portal.business.file.File;
import fr.paris.lutece.portal.service.i18n.I18nService;
import fr.paris.lutece.portal.service.template.AppTemplateService;
import fr.paris.lutece.test.LuteceTestCase;

/**
 * A response with a file that its store does not find any more is still displayed, with the other files
 */
public class LostFileTemplateTest extends LuteceTestCase
{
    private static final String NOT_FOUND = "forms.entry.files.notFound";

    private static Response response( File file )
    {
        Response response = new Response( );
        response.setFile( file );
        return response;
    }

    private static String render( String strTemplate )
    {
        File lost = new File( );
        lost.setIdFile( 12 );
        lost.setFileKey( "lost-key" );
        File present = new File( );
        present.setIdFile( 13 );
        present.setFileKey( "key" );
        present.setTitle( "present.pdf" );
        present.setSize( 2048 );
        present.setUrl( "servlet/file?data=x" );

        Entry entry = new Entry( );
        entry.setIdEntry( 5 );
        entry.setTitle( "Files" );
        entry.setCSSClass( "" );

        Map<String, Object> model = new HashMap<>( );
        model.put( "entry", entry );
        model.put( "entry_iteration_number", 0 );
        model.put( "list_responses", new ArrayList<>( List.of( response( lost ), response( present ) ) ) );
        return AppTemplateService.getTemplate( strTemplate, Locale.FRENCH, model ).getHtml( );
    }

    @Test
    public void testLostFile( )
    {
        for ( String strTemplate : new String [ ] { "admin/plugins/forms/entries/readonly_entry_type_file.html", "skin/plugins/forms/entries/readonly_entry_type_file.html" } )
        {
            String strHtml = render( strTemplate );
            assertTrue( strHtml.contains( I18nService.getLocalizedString( NOT_FOUND, Locale.FRENCH ) ), strTemplate );
            assertTrue( strHtml.contains( "present.pdf" ) && strHtml.contains( "2 Ko" ), strTemplate );
            assertFalse( I18nService.getLocalizedString( NOT_FOUND, Locale.FRENCH ).isEmpty( ) );
        }
    }
}
