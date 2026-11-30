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
package fr.paris.lutece.plugins.forms.web;

import org.junit.jupiter.api.Test;

import fr.paris.lutece.plugins.forms.business.Form;
import fr.paris.lutece.plugins.forms.web.CaptchaPassage.Place;
import fr.paris.lutece.test.LuteceTestCase;

/**
 * The save of a response requires every captcha the form displays on the way to it, whatever the action that saves
 */
public class CaptchaPassageTest extends LuteceTestCase
{
    @Test
    public void testFinalStepCaptchaIsRequiredWhateverTheAction( )
    {
        Form form = form( false, true, false, false );
        CaptchaPassage passage = new CaptchaPassage( );

        // saving from the summary does not check the final step captcha: the passage is missing
        assertFalse( passage.isComplete( form, true ) );

        passage.pass( Place.FINAL_STEP );
        assertTrue( passage.isComplete( form, true ) );
    }

    @Test
    public void testSummaryCaptchaIsRequiredWhenTheSummaryIsDisplayed( )
    {
        CaptchaPassage passage = new CaptchaPassage( );

        // saving directly from the final step skips the summary and its captcha
        assertFalse( passage.isComplete( form( false, false, true, true ), true ) );

        passage.pass( Place.SUMMARY );
        assertTrue( passage.isComplete( form( false, false, true, true ), true ) );

        // a captcha of the summary is not displayed when the form has no summary
        assertTrue( new CaptchaPassage( ).isComplete( form( false, false, true, false ), true ) );
    }

    @Test
    public void testEveryDisplayedCaptchaIsRequired( )
    {
        Form form = form( true, true, true, true );
        CaptchaPassage passage = new CaptchaPassage( );
        passage.pass( Place.FINAL_STEP );
        passage.pass( Place.SUMMARY );

        assertFalse( passage.isComplete( form, true ) );

        passage.pass( Place.INITIAL_STEP );
        assertTrue( passage.isComplete( form, true ) );
    }

    @Test
    public void testPassagesAreConsumed( )
    {
        Form form = form( false, true, false, false );
        CaptchaPassage passage = new CaptchaPassage( );
        passage.pass( Place.FINAL_STEP );
        passage.reset( );

        assertFalse( passage.isComplete( form, true ) );
    }

    @Test
    public void testSubmissionConsumesFinalAndSummaryCaptchas( )
    {
        Form form = form( true, true, true, true );
        CaptchaPassage passage = new CaptchaPassage( );
        passage.pass( Place.INITIAL_STEP );
        passage.pass( Place.FINAL_STEP );
        passage.pass( Place.SUMMARY );

        // a submission refused by a control checked on save, made from a later step: the initial step captcha is kept
        passage.consume( false );
        assertFalse( passage.isComplete( form, true ) );
        passage.pass( Place.FINAL_STEP );
        passage.pass( Place.SUMMARY );
        assertTrue( passage.isComplete( form, true ) );

        // made from the initial step (one step form): every captcha is solved again
        passage.consume( true );
        passage.pass( Place.FINAL_STEP );
        passage.pass( Place.SUMMARY );
        assertFalse( passage.isComplete( form, true ) );
    }

    @Test
    public void testNoCaptchaService( )
    {
        assertTrue( new CaptchaPassage( ).isComplete( form( true, true, true, true ), false ) );
        assertTrue( new CaptchaPassage( ).isComplete( form( false, false, false, false ), true ) );
    }

    private static Form form( boolean bInitial, boolean bFinal, boolean bRecap, boolean bSummary )
    {
        Form form = new Form( );
        form.setCaptchaStepInitial( bInitial );
        form.setCaptchaStepFinal( bFinal );
        form.setCaptchaRecap( bRecap );
        form.setDisplaySummary( bSummary );

        return form;
    }
}
