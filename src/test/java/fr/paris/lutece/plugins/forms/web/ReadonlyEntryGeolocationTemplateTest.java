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

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.IOException;
import java.io.StringWriter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import freemarker.cache.FileTemplateLoader;
import freemarker.cache.MultiTemplateLoader;
import freemarker.cache.StringTemplateLoader;
import freemarker.cache.TemplateLoader;
import freemarker.core.HTMLOutputFormat;
import freemarker.template.Configuration;
import freemarker.template.TemplateException;

/**
 * The map of the back office view of a geolocation response uses the tiles URL configured in
 * module-genericattributes-openstreetmap (the tilesUrl of the map provider, as OpenStreetMapTemplate.html does), and falls
 * back to the default OpenStreetMap tiles when the provider gives none. The core macros and the functions of the forms
 * templates are replaced by stand-ins: only the FreeMarker engine is needed.
 */
public class ReadonlyEntryGeolocationTemplateTest
{
    private static final String TEMPLATES_ROOT = "webapp/WEB-INF/templates";
    private static final String TEMPLATE = "admin/plugins/forms/entries/readonly_entry_type_geolocation.html";
    private static final String MACROS = "macros.ftl";
    private static final String MACROS_CONTENT = "<#macro row rest...><#nested></#macro><#macro columns rest...><#nested></#macro>"
            + "<#macro p rest...><p><#nested></p></#macro>"
            + "<#function buildEntryName entry iteration><#return 'nIt' + iteration + '_attribute' + entry.idEntry></#function>"
            + "<#function getFieldValueByCode entry code><#return '1'></#function>"
            + "<#function getResponseContainingTheFieldWithCode responses code>"
            + "<#list responses as response><#if response.code == code><#return response></#if></#list></#function>";
    private static final String TILES_URL = "https://tiles.example.org/osm/{z}/{x}/{y}.png?key=a&b=c";

    private static String render( Map<String, Object> mapProvider ) throws IOException, TemplateException
    {
        StringTemplateLoader macros = new StringTemplateLoader( );
        macros.putTemplate( MACROS, MACROS_CONTENT );
        Configuration cfg = new Configuration( Configuration.VERSION_2_3_32 );
        cfg.setOutputFormat( HTMLOutputFormat.INSTANCE );
        cfg.setAutoEscapingPolicy( Configuration.ENABLE_IF_DEFAULT_AUTO_ESCAPING_POLICY );
        cfg.setTemplateLoader( new MultiTemplateLoader( new TemplateLoader [ ] {
                macros, new FileTemplateLoader( new File( TEMPLATES_ROOT ) )
        } ) );
        cfg.addAutoInclude( MACROS );

        Map<String, Object> entry = new HashMap<>( );
        entry.put( "idEntry", 7 );
        entry.put( "title", "Lieu" );
        entry.put( "onlyDisplayInBack", false );
        entry.put( "mapProvider", mapProvider );
        Map<String, Object> model = new HashMap<>( );
        model.put( "entry", entry );
        model.put( "entry_iteration_number", 0 );
        model.put( "list_responses", List.of( response( "address", "1 rue de Rivoli" ), response( "X", "2.35" ), response( "Y", "48.85" ) ) );
        StringWriter writer = new StringWriter( );
        cfg.getTemplate( TEMPLATE ).process( model, writer );

        return writer.toString( );
    }

    private static Map<String, Object> response( String strCode, String strValue )
    {
        return Map.of( "code", strCode, "toStringValueResponse", strValue );
    }

    /**
     * The configured tiles URL reaches the map element (HTML-escaped as an attribute value) and the script uses it
     *
     * @throws Exception
     *             if the rendering fails
     */
    @Test
    public void testConfiguredTilesUrlIsGivenToTheMap( ) throws Exception
    {
        String strHtml = render( Map.of( "key", "openstreetmap", "tilesUrl", TILES_URL ) );

        assertTrue( strHtml.contains( "data-tiles-url=\"https://tiles.example.org/osm/{z}/{x}/{y}.png?key=a&amp;b=c\"" ), strHtml );
        assertTrue( strHtml.contains( "L.tileLayer(mapElement.dataset.tilesUrl || L_tiles, L_options)" ), strHtml );
    }

    /**
     * A provider without tiles URL gives an empty attribute: the script falls back to the default OpenStreetMap tiles
     *
     * @throws Exception
     *             if the rendering fails
     */
    @Test
    public void testNoTilesUrlFallsBackToDefault( ) throws Exception
    {
        String strHtml = render( Map.of( "key", "openstreetmap" ) );

        assertTrue( strHtml.contains( "data-tiles-url=\"\"" ), strHtml );
        assertTrue( strHtml.contains( "const L_tiles = 'https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png';" ), strHtml );
    }
}
