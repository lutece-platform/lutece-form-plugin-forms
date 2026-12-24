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
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;

import jakarta.servlet.http.HttpServletResponse;

/**
 * Writes a whole body to a response that the bean answers by itself (JSON result, export)
 */
final class ResponseBodyWriter
{
    private ResponseBodyWriter( )
    {
    }

    /**
     * Writes the body in UTF-8 with its length in bytes, flushes it, then closes the writer so that nothing the controller JSP adds afterwards reaches
     * the client. When the writer of a response not yet committed is closed, the server (Open Liberty) sets the length to the number of characters
     * written: every accent then puts a byte beyond the length, which cuts the body or corrupts the next response of the connection.
     *
     * @param response
     *            the response, its content type already set
     * @param strBody
     *            the body
     * @throws IOException
     *             if the body cannot be written
     */
    static void write( HttpServletResponse response, String strBody ) throws IOException
    {
        byte [ ] body = strBody.getBytes( StandardCharsets.UTF_8 );
        response.setCharacterEncoding( StandardCharsets.UTF_8.name( ) );
        response.setContentLength( body.length );
        PrintWriter writer = response.getWriter( );
        writer.print( strBody );
        writer.flush( );
        writer.close( );
    }
}
