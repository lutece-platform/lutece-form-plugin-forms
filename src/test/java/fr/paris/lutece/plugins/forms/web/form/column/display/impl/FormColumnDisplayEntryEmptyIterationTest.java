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
package fr.paris.lutece.plugins.forms.web.form.column.display.impl;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

import org.junit.jupiter.api.Test;

import fr.paris.lutece.plugins.forms.business.form.column.FormColumnCell;
import fr.paris.lutece.plugins.forms.util.LuceneUtils;
import fr.paris.lutece.test.LuteceTestCase;

/**
 * An iteration of a repeatable group left empty is shown as a dash in the multiview cell (LUT-36220)
 */
public class FormColumnDisplayEntryEmptyIterationTest extends LuteceTestCase
{
    @Test
    public void testEmptyIterationShownAsADash( )
    {
        Map<String, Object> mapValues = new LinkedHashMap<>( );
        mapValues.put( LuceneUtils.createLuceneEntryKey( "question_42", 0 ), "0601" );
        mapValues.put( LuceneUtils.createLuceneEntryKey( "question_42", 1 ), "" );
        mapValues.put( LuceneUtils.createLuceneEntryKey( "question_42", 2 ), "0603" );
        FormColumnCell cell = new FormColumnCell( );
        cell.setFormColumnCellValues( mapValues );

        String strHtml = new FormColumnDisplayEntry( ).buildFormColumnCellTemplate( cell, Locale.FRENCH );

        assertTrue( strHtml.contains( "0601, -, 0603" ), strHtml );
        assertTrue( strHtml.contains( "title=\"0601, -, 0603\"" ), "the tooltip too: " + strHtml );
    }

    @Test
    public void testNoValueGivesAnEmptyCell( )
    {
        String strHtml = new FormColumnDisplayEntry( ).buildFormColumnCellTemplate( new FormColumnCell( ), Locale.FRENCH );

        assertTrue( !strHtml.contains( "-" ) || !strHtml.contains( "forms-cell-clamp" ), "no value: no dash " + strHtml );
    }
}
