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
package fr.paris.lutece.plugins.forms.web.admin;

import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;

import fr.paris.lutece.portal.business.file.File;
import fr.paris.lutece.portal.business.physicalfile.PhysicalFile;
import fr.paris.lutece.test.LuteceTestCase;

/**
 * The PDF template of the multiview, rendered by FreeMarker for every PDF export, must be an HTML or FreeMarker file in UTF-8 text
 */
public class MultiviewPdfTemplateTest extends LuteceTestCase
{
    @Test
    public void testHtmlTemplateIsAccepted( )
    {
        assertTrue( MultiviewFormsJspBean.isPdfTemplate( file( "template.html", "<p>${cell.value}</p>".getBytes( StandardCharsets.UTF_8 ) ) ) );
        assertTrue( MultiviewFormsJspBean.isPdfTemplate( file( "Template.FTL", "<p>é</p>".getBytes( StandardCharsets.UTF_8 ) ) ) );
    }

    @Test
    public void testOtherFileIsRefused( )
    {
        assertFalse( MultiviewFormsJspBean.isPdfTemplate( file( "template.exe", "<p></p>".getBytes( StandardCharsets.UTF_8 ) ) ) );
        assertFalse( MultiviewFormsJspBean.isPdfTemplate( file( "template.html.exe", "<p></p>".getBytes( StandardCharsets.UTF_8 ) ) ) );
        assertFalse( MultiviewFormsJspBean.isPdfTemplate( file( "template.html", new byte [ ] {
                (byte) 0xC3, (byte) 0x28, 0x00, (byte) 0xFF
        } ) ) );
        assertFalse( MultiviewFormsJspBean.isPdfTemplate( file( null, new byte [ 0] ) ) );
        assertFalse( MultiviewFormsJspBean.isPdfTemplate( file( "template.html", null ) ) );
    }

    private static File file( String strName, byte [ ] content )
    {
        File file = new File( );
        file.setTitle( strName );
        PhysicalFile physicalFile = new PhysicalFile( );
        physicalFile.setValue( content );
        file.setPhysicalFile( physicalFile );

        return file;
    }
}
