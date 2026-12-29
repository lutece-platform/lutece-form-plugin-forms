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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * The former index is deleted only when the new one is in its place
 */
public class LuceneFormSearchFactorySwapTest
{
    @TempDir
    Path _dir;

    @Test
    public void testNewIndexReplacesTheFormerOne( ) throws IOException
    {
        Path main = index( "index", "former" );
        // left by an instance stopped during a swap
        index( "index.former", "older" );

        LuceneFormSearchFactory.moveNewIndex( index( "index_temp", "new" ), main );

        assertEquals( "new", Files.readString( main.resolve( "segments" ) ) );
        assertFalse( Files.exists( _dir.resolve( "index.former" ) ) );
        assertFalse( Files.exists( _dir.resolve( "index_temp" ) ) );
    }

    @Test
    public void testFirstIndex( ) throws IOException
    {
        Path main = _dir.resolve( "index" );
        LuceneFormSearchFactory.moveNewIndex( index( "index_temp", "new" ), main );
        assertEquals( "new", Files.readString( main.resolve( "segments" ) ) );
    }

    @Test
    public void testFormerIndexIsKeptWhenTheNewOneCannotBeMoved( ) throws IOException
    {
        Path main = index( "index", "former" );

        assertThrows( UncheckedIOException.class, ( ) -> LuceneFormSearchFactory.moveNewIndex( _dir.resolve( "missing" ), main ) );

        assertEquals( "former", Files.readString( main.resolve( "segments" ) ) );
        assertFalse( Files.exists( _dir.resolve( "index.former" ) ) );
    }

    private Path index( String strName, String strContent ) throws IOException
    {
        Path dir = Files.createDirectory( _dir.resolve( strName ) );
        Files.writeString( dir.resolve( "segments" ), strContent );
        return dir;
    }
}
