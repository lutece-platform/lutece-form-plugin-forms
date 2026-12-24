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

import java.io.IOException;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;

import fr.paris.lutece.test.LuteceTestCase;
import fr.paris.lutece.test.mocks.MockHttpServletResponse;

/**
 * The bodies written by the beans announce their length in bytes
 */
public class ResponseBodyWriterTest extends LuteceTestCase
{
    /**
     * An accented body announces its length in bytes, not in characters: a length in characters cuts the body (export) or leaves bytes after it on the
     * connection (form builder)
     */
    @Test
    public void testLengthOfAnAccentedBodyIsInBytes( ) throws IOException
    {
        String strBody = "{\"message\":\"Cette étape n'appartient plus au formulaire.\",\"title\":\"Été à Paris\"}";
        LengthCapturingResponse response = new LengthCapturingResponse( );

        ResponseBodyWriter.write( response, strBody );

        int nBytes = strBody.getBytes( StandardCharsets.UTF_8 ).length;
        assertTrue( nBytes > strBody.length( ) );
        assertEquals( nBytes, response.getLength( ) );
        assertEquals( strBody, response.getContentAsString( ) );
        assertEquals( StandardCharsets.UTF_8.name( ), response.getCharacterEncoding( ) );
    }

    /**
     * The mock response keeps no length: it is kept here
     */
    private static final class LengthCapturingResponse extends MockHttpServletResponse
    {
        private long _lLength = -1;

        @Override
        public void setContentLength( int nLength )
        {
            _lLength = nLength;
        }

        long getLength( )
        {
            return _lLength;
        }
    }
}
