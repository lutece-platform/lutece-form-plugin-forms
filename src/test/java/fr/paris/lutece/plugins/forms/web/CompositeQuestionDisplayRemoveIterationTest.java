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

import static org.junit.jupiter.api.Assertions.assertArrayEquals;

import org.junit.jupiter.api.Test;

/**
 * The value of the remove iteration button is read without failing: a malformed value (posted by hand) gave an internal error
 * (NumberFormatException) when the step was displayed again with a question having a confirmation field
 */
public class CompositeQuestionDisplayRemoveIterationTest
{
    @Test
    public void testValidValue( )
    {
        assertArrayEquals( new int [ ] { 12, 3 }, CompositeQuestionDisplay.parseIterationToRemove( "12_3" ) );
    }

    @Test
    public void testMalformedValues( )
    {
        int [ ] invalid = { -1, -1 };
        assertArrayEquals( invalid, CompositeQuestionDisplay.parseIterationToRemove( "x" ) );
        assertArrayEquals( invalid, CompositeQuestionDisplay.parseIterationToRemove( null ) );
        assertArrayEquals( invalid, CompositeQuestionDisplay.parseIterationToRemove( "" ) );
        assertArrayEquals( invalid, CompositeQuestionDisplay.parseIterationToRemove( "1_2_3" ) );
        assertArrayEquals( new int [ ] { -1, 2 }, CompositeQuestionDisplay.parseIterationToRemove( "a_2" ) );
        assertArrayEquals( new int [ ] { 1, -1 }, CompositeQuestionDisplay.parseIterationToRemove( "1_b" ) );
    }
}
