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
package fr.paris.lutece.plugins.forms.export.csv;

import org.apache.commons.lang3.StringUtils;

import fr.paris.lutece.plugins.forms.business.Question;

/**
 * This class provides utilitary methods for CSV export
 *
 */
public final class CSVUtil
{
    private static final String ITERATION_PREFIX = " (";
    private static final String ITERATION_SUFFIX = ")";
    private static final String QUOTE = "\"";
    private static final String FORMULA_FIRST_CHARACTERS = "=+-@\t\r";
    private static final String FORMULA_CHARACTERS = "=+-@";
    private static final String FORMULA_ESCAPE = "'";

    /**
     * Constructor
     */
    private CSVUtil( )
    {

    }

    /**
     * Builds the column name for the specified question
     * 
     * @param question
     *            the question
     * @param isIteration TODO
     * @return the column name
     */
    public static String buildColumnName( Question question, boolean isIteration )
    {
        String strColumnName = question.getTitle( );

        if ( isIteration )
        {
            strColumnName = new StringBuilder( question.getTitle( ) ).append( ITERATION_PREFIX ).append( question.getIterationNumber( ) + 1)
                    .append( ITERATION_SUFFIX ).toString( );
        }

        return strColumnName;
    }
    /**
     * Builds the column name for the specified question
     *
     * @param question
     *            the question
     * @param  iteration number
     * @return the column name
     */
    public static String buildColumnName( String questionTitle, int iterationNumber )
    {
        String strColumnName = questionTitle;


            strColumnName = new StringBuilder( questionTitle ).append( ITERATION_PREFIX ).append( iterationNumber + 1)
                    .append( ITERATION_SUFFIX ).toString( );

        return strColumnName;
    }

    /**
     * Make the specified value safe for the CSV export: one quoted cell whatever it holds (its quotes are doubled, so neither a quote, a separator
     * nor a line break ends the cell), and never read as a formula by a spreadsheet: a value starting with =, +, -, @, a tab or a carriage return is
     * prefixed with an apostrophe, as OWASP recommends, and so is a value whose first visible character is =, +, -, @ after blanks a spreadsheet may
     * trim (spaces, line breaks, no-break spaces, invisible format characters). A value that only starts with a blank stays as it is.
     *
     * @param strValue
     *            the value
     * @return the safe value
     */
    static String safeString( String strValue )
    {
        String strSafeValue = ( strValue == null ) ? StringUtils.EMPTY : strValue;

        if ( isFormula( strSafeValue ) )
        {
            strSafeValue = FORMULA_ESCAPE + strSafeValue;
        }

        return QUOTE + strSafeValue.replace( QUOTE, QUOTE + QUOTE ) + QUOTE;
    }

    /**
     * Tells whether a spreadsheet may read the value as a formula
     *
     * @param strValue
     *            the value, not null
     * @return true if the value must be neutralized
     */
    private static boolean isFormula( String strValue )
    {
        if ( strValue.isEmpty( ) )
        {
            return false;
        }

        if ( FORMULA_FIRST_CHARACTERS.indexOf( strValue.charAt( 0 ) ) >= 0 )
        {
            return true;
        }

        int nIndex = 0;

        while ( nIndex < strValue.length( ) && isBlank( strValue.charAt( nIndex ) ) )
        {
            nIndex++;
        }

        return nIndex < strValue.length( ) && FORMULA_CHARACTERS.indexOf( strValue.charAt( nIndex ) ) >= 0;
    }

    /**
     * Tells whether a character is a blank a spreadsheet may trim or not show: a white space, a space separator (no-break spaces included) or an
     * invisible format character (zero width space, byte order mark...)
     *
     * @param c
     *            the character
     * @return true if the character is a blank
     */
    private static boolean isBlank( char c )
    {
        return Character.isWhitespace( c ) || Character.isSpaceChar( c ) || Character.getType( c ) == Character.FORMAT;
    }
}
