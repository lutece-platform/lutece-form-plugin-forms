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
package fr.paris.lutece.plugins.forms.export.pdffull;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/**
 * An attachment of the full PDF export is written under a plain name inside the export directory, whatever the title of its file
 */
public class PdfFullAttachmentNameTest
{
    @Test
    public void testPlainNameKept( )
    {
        assertEquals( "photo-2026-12-01.png", PdfFullFileGenerator.safeAttachmentName( "photo-2026-12-01.png" ) );
        assertEquals( "été_1.jpg", PdfFullFileGenerator.safeAttachmentName( "été 1.jpg" ) );
    }

    @Test
    public void testDirectoriesRemoved( )
    {
        assertEquals( "y-2026.png", PdfFullFileGenerator.safeAttachmentName( "x/y-2026.png" ) );
        assertEquals( "passwd-2026.png", PdfFullFileGenerator.safeAttachmentName( "../../../etc/passwd-2026.png" ) );
        assertEquals( "tmp-2026.png", PdfFullFileGenerator.safeAttachmentName( "/var/tmp-2026.png" ) );
        assertEquals( "b-2026.png", PdfFullFileGenerator.safeAttachmentName( "a\\b-2026.png" ) );
    }

    @Test
    public void testNeverEmptyNorHidden( )
    {
        assertEquals( "attachment", PdfFullFileGenerator.safeAttachmentName( null ) );
        assertEquals( "attachment", PdfFullFileGenerator.safeAttachmentName( ".." ) );
        assertEquals( "attachment", PdfFullFileGenerator.safeAttachmentName( "dir/" ) );
        assertEquals( "x.png", PdfFullFileGenerator.safeAttachmentName( "..x.png" ) );
    }
}
