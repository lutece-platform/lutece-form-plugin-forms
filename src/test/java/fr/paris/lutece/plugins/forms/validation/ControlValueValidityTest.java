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
package fr.paris.lutece.plugins.forms.validation;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;

import org.junit.jupiter.api.Test;

import fr.paris.lutece.plugins.forms.business.Control;
import fr.paris.lutece.test.LuteceTestCase;

/**
 * The value of a control that would refuse all the answers is refused when the control is saved
 */
public class ControlValueValidityTest extends LuteceTestCase
{
    private static void check( IValidator validator, String [ ] valid, String [ ] invalid )
    {
        for ( String strValue : valid )
        {
            assertTrue( validator.isValidControlValue( strValue ), strValue );
        }
        for ( String strValue : invalid )
        {
            assertFalse( validator.isValidControlValue( strValue ), String.valueOf( strValue ) );
        }
    }

    @Test
    public void testNumber( )
    {
        check( new NumberSuperiorValidator( "bean", "name", new ArrayList<>( ) ), new String [ ] { "1", "-2.5", "3,5" }, new String [ ] { "", null, "ten", "NaN" } );
    }

    @Test
    public void testDate( )
    {
        check( new DateInferiorValidator( "bean", "name", new ArrayList<>( ) ), new String [ ] { "2026-12-29", "2026-12-29 00:00:00" },
                new String [ ] { "", null, "29/12/2026", "2026-13-45", "2026-02-30", "2026-01-01abc" } );
    }

    @Test
    public void testDays( )
    {
        check( new DayDelayMaximumValidator( "bean", "name", new ArrayList<>( ) ), new String [ ] { "0", "30" }, new String [ ] { "", null, "-1", "1.5", "a" } );
    }

    /**
     * A date control can be opened again, whatever the form of its value
     */
    @Test
    public void testDateDisplay( )
    {
        DateInferiorValidator validator = new DateInferiorValidator( "bean", "name", new ArrayList<>( ) );
        Control control = new Control( );
        // the date picker sends the time too, a value that comes from an import may be only a date
        for ( String strValue : new String [ ] { "2026-12-29 00:00:00", "2026-12-29" } )
        {
            control.setValue( strValue );
            assertTrue( validator.isValidControlValue( strValue ) );
            assertTrue( validator.getDisplayHtml( control ).contains( "2026-12-29" ), strValue );
        }

        // kept by an import: the control can be opened to be corrected
        for ( String strValue : new String [ ] { "29/12/2026", "abc", "2026-12", null } )
        {
            control.setValue( strValue );
            assertTrue( validator.getDisplayHtml( control ).contains( "name=\"value\"" ), String.valueOf( strValue ) );
        }
    }
}
