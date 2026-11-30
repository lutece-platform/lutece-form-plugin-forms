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

import java.io.Serializable;
import java.util.EnumSet;
import java.util.Set;

import fr.paris.lutece.plugins.forms.business.Form;

/**
 * The captchas a response being filled in has passed. Each captcha is checked where it is displayed (initial step, final step, summary); the
 * save of the response requires every captcha the form displays on the way to it, whatever the action that saves, and the passages are forgotten
 * once the response is saved.
 */
class CaptchaPassage implements Serializable
{
    private static final long serialVersionUID = 1L;

    /**
     * The places where a form displays a captcha
     */
    enum Place
    {
        INITIAL_STEP,
        FINAL_STEP,
        SUMMARY
    }

    private final Set<Place> _setPassed = EnumSet.noneOf( Place.class );

    /**
     * Records a captcha solved at a place
     *
     * @param place
     *            the place
     */
    void pass( Place place )
    {
        _setPassed.add( place );
    }

    /**
     * Forgets the captchas passed (new response, response saved)
     */
    void reset( )
    {
        _setPassed.clear( );
    }

    /**
     * Consumes the captchas of a submission of the response (saved, or refused by the validation): the captchas of the final step and of the
     * summary are solved again at the next submission. The captcha of the initial step is kept when the submission is made from another step,
     * where it is not displayed again
     *
     * @param bFromInitialStep
     *            true if the submission is made from the initial step
     */
    void consume( boolean bFromInitialStep )
    {
        _setPassed.remove( Place.FINAL_STEP );
        _setPassed.remove( Place.SUMMARY );
        if ( bFromInitialStep )
        {
            _setPassed.remove( Place.INITIAL_STEP );
        }
    }

    /**
     * Tells whether the response can be saved: every captcha the form displays on the way to the save was passed
     *
     * @param form
     *            the form
     * @param bCaptchaResolvable
     *            true if a captcha service is available (no captcha is displayed otherwise)
     * @return true if the response can be saved
     */
    boolean isComplete( Form form, boolean bCaptchaResolvable )
    {
        if ( !bCaptchaResolvable )
        {
            return true;
        }

        return ( !form.isCaptchaStepInitial( ) || _setPassed.contains( Place.INITIAL_STEP ) )
                && ( !form.isCaptchaStepFinal( ) || _setPassed.contains( Place.FINAL_STEP ) )
                && ( !( form.isCaptchaRecap( ) && form.isDisplaySummary( ) ) || _setPassed.contains( Place.SUMMARY ) );
    }
}
