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

import org.junit.jupiter.api.Test;
import java.util.List;
import java.util.Map;

import fr.paris.lutece.plugins.forms.business.Question;
import fr.paris.lutece.test.LuteceTestCase;

public class CSVHeaderTest extends LuteceTestCase
{

    @Test
    public void testAddHeader( )
    {
        Question q1 = getQuestion( 3, 0 );
        Question q2 = getQuestion( 2, 0 );
        Question q3 = getQuestion( 1, 0 );

        CSVHeader header = new CSVHeader( );

        header.addHeader( q1 );
        header.addHeader( q2 );
        header.addHeader( q3 );

        List<Question> questions = header.getQuestionColumns( );

        assertNotNull( questions );
        assertEquals( 3, questions.size( ) );
        assertEquals( q1, questions.get( 0 ) );
        assertEquals( q2, questions.get( 1 ) );
        assertEquals( q3, questions.get( 2 ) );
    }

    @Test
    public void testAddHeaderSameQuestion( )
    {
        Question q1 = getQuestion( 1, 0 );
        Question q1_bis = getQuestion( 1, 0 );

        CSVHeader header = new CSVHeader( );

        header.addHeader( q1 );
        header.addHeader( q1_bis );

        List<Question> questions = header.getQuestionColumns( );

        assertNotNull( questions );
        assertEquals( 1, questions.size( ) );
        assertEquals( q1, questions.get( 0 ) );
    }

    @Test
    public void testAddHeaderIteration( )
    {
        Question q1 = getQuestion( 1, 0 );
        Question q2 = getQuestion( 2, 0 );
        Question q1_bis = getQuestion( 1, 1 );

        CSVHeader header = new CSVHeader( );

        header.addHeader( q1 );
        header.addHeader( q2 );
        header.addHeader( q1_bis );

        List<Question> questions = header.getQuestionColumns( );

        assertNotNull( questions );
        assertEquals( 3, questions.size( ) );
        assertEquals( q1, questions.get( 0 ) );
        assertEquals( q1_bis, questions.get( 1 ) );
        assertEquals( q2, questions.get( 2 ) );
    }

    @Test
    public void testAddHeaderIterationWithHole( )
    {
        Question q1 = getQuestion( 1, 0 );
        Question q2 = getQuestion( 2, 0 );
        Question q1_bis = getQuestion( 1, 2 );
        Question q1_ter = getQuestion( 1, 1 );

        CSVHeader header = new CSVHeader( );

        header.addHeader( q1 );
        header.addHeader( q2 );
        header.addHeader( q1_bis );
        header.addHeader( q1_ter );

        List<Question> questions = header.getQuestionColumns( );

        assertNotNull( questions );
        assertEquals( 4, questions.size( ) );
        assertEquals( q1, questions.get( 0 ) );
        assertEquals( q1_ter, questions.get( 1 ) );
        assertEquals( q1_bis, questions.get( 2 ) );
        assertEquals( q2, questions.get( 3 ) );
    }

    @Test
    public void testOrderColumnsGroupIterationByIteration( )
    {
        // q1 alone, q2/q3 in the group of display 10 (3 iterations), q4 alone, q5 not exportable
        List<Question> questions = List.of( getQuestion( 1, 0 ), getQuestion( 2, 0 ), getQuestion( 3, 0 ), getQuestion( 4, 0 ), getQuestion( 5, 0 ) );
        Map<Integer, Integer> mapMaxIteration = Map.of( 1, 0, 2, 2, 3, 2, 4, 0 );
        Map<Integer, Integer> mapIdParentDisplay = Map.of( 1, 0, 2, 10, 3, 10, 4, 0, 5, 0 );

        List<String> columns = CSVHeader.orderColumns( questions, mapMaxIteration, mapIdParentDisplay ).stream( )
                .map( q -> q.getId( ) + "-" + q.getIterationNumber( ) ).toList( );

        assertEquals( List.of( "1-0", "2-0", "3-0", "2-1", "3-1", "2-2", "3-2", "4-0" ), columns );
    }

    private Question getQuestion( int nId, int nIterationNumber )
    {
        Question question = new Question( );
        question.setId( nId );
        question.setIterationNumber( nIterationNumber );
        return question;
    }

}
