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

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/**
 * A value of a response is one cell of the CSV export, never a formula
 */
public class CSVUtilSafeStringTest
{
    @Test
    public void testPlainValues( )
    {
        assertEquals( "\"\"", CSVUtil.safeString( null ) );
        assertEquals( "\"\"", CSVUtil.safeString( "" ) );
        assertEquals( "\"Paris; 75001\"", CSVUtil.safeString( "Paris; 75001" ) );
        assertEquals( "\"line 1\nline 2\"", CSVUtil.safeString( "line 1\nline 2" ) );
    }

    @Test
    public void testQuotesAreDoubled( )
    {
        assertEquals( "\"x\"\";\"\"y\"", CSVUtil.safeString( "x\";\"y" ) );
    }

    @Test
    public void testFormulasAreNeutralized( )
    {
        assertEquals( "\"'=1+1\"", CSVUtil.safeString( "=1+1" ) );
        assertEquals( "\"'+33 1 00\"", CSVUtil.safeString( "+33 1 00" ) );
        assertEquals( "\"'-2\"", CSVUtil.safeString( "-2" ) );
        assertEquals( "\"'@SUM(A1)\"", CSVUtil.safeString( "@SUM(A1)" ) );
        assertEquals( "\"'\tx\"", CSVUtil.safeString( "\tx" ) );
        assertEquals( "\"'\rx\"", CSVUtil.safeString( "\rx" ) );
        assertEquals( "\"a=1\"", CSVUtil.safeString( "a=1" ) );
        assertEquals( "\"'\n=1+1\"", CSVUtil.safeString( "\n=1+1" ) );
        assertEquals( "\"'  =1+1\"", CSVUtil.safeString( "  =1+1" ) );
        assertEquals( "\"  a\"", CSVUtil.safeString( "  a" ) );
    }

    /**
     * A formula after blanks a spreadsheet may trim or not show is neutralized: no-break spaces, invisible format characters
     */
    @Test
    public void testFormulasAfterInvisibleBlanksAreNeutralized( )
    {
        assertEquals( "\"'\u00A0=1+1\"", CSVUtil.safeString( "\u00A0=1+1" ) );
        assertEquals( "\"'\u202F\u2007+1\"", CSVUtil.safeString( "\u202F\u2007+1" ) );
        assertEquals( "\"'\u200B=1+1\"", CSVUtil.safeString( "\u200B=1+1" ) );
        assertEquals( "\"'\uFEFF@SUM(A1)\"", CSVUtil.safeString( "\uFEFF@SUM(A1)" ) );
        assertEquals( "\"'\n \u00A0-2\"", CSVUtil.safeString( "\n \u00A0-2" ) );
    }

    /**
     * A value that only starts with a line break or a no-break space, without formula, stays as it is
     */
    @Test
    public void testLeadingBlanksWithoutFormulaStay( )
    {
        assertEquals( "\"\nline\"", CSVUtil.safeString( "\nline" ) );
        assertEquals( "\"\n\nNote: a=1\"", CSVUtil.safeString( "\n\nNote: a=1" ) );
        assertEquals( "\"\u00A0a\"", CSVUtil.safeString( "\u00A0a" ) );
        assertEquals( "\"\n\"", CSVUtil.safeString( "\n" ) );
    }
}
