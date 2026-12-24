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
package fr.paris.lutece.plugins.forms.web.form.filter.display.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;

import jakarta.servlet.http.HttpServletRequest;

import org.junit.jupiter.api.Test;

import fr.paris.lutece.plugins.forms.util.FormMultiviewFormsNameConstants;
import fr.paris.lutece.plugins.forms.util.ReferenceListFactory;
import fr.paris.lutece.test.mocks.MockHttpServletRequest;
import fr.paris.lutece.util.ReferenceList;

/**
 * When the user sees a single form, the multiview shows no list to choose it: that form is the filter of the form, even when the request asks
 * for all the forms (id_form=-1), otherwise the export, which needs a chosen form, can not be requested (LUT-36388)
 */
public class FormFilterDisplayFormsSingleFormTest
{
    private static final String ID_FORM = "7";
    private static final String ID_OTHER_FORM = "8";

    /**
     * A filter display whose visible forms are given, instead of read from the database with the rights of the user
     */
    private static FormFilterDisplayForms displayWithForms( String... ids )
    {
        ReferenceList list = new ReferenceList( );
        list.addItem( ReferenceListFactory.DEFAULT_CODE, "" );
        for ( String strId : ids )
        {
            list.addItem( strId, "Form " + strId );
        }

        return new FormFilterDisplayForms( )
        {
            @Override
            ReferenceList getAuthorizedFormList( HttpServletRequest request )
            {
                return list;
            }
        };
    }

    private static MockHttpServletRequest requestWithIdForm( String strIdForm )
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        if ( strIdForm != null )
        {
            request.addParameter( FormMultiviewFormsNameConstants.PARAMETER_ID_FORM, strIdForm );
        }
        return request;
    }

    /**
     * All the forms asked with a single visible form: the form is selected
     */
    @Test
    public void testAllFormsWithASingleFormSelectsTheForm( )
    {
        FormFilterDisplayForms display = displayWithForms( ID_FORM );
        Map<String, Object> map = display.getFilterDisplayMapValues( requestWithIdForm( FormFilterDisplayForms.DEFAULT_ID_FORM ) );

        assertEquals( ID_FORM, display.getValue( ) );
        assertEquals( ID_FORM, map.get( FormMultiviewFormsNameConstants.FILTER_ID_FORM ) );
    }

    /**
     * No form asked with a single visible form: the form is selected
     */
    @Test
    public void testNoFormWithASingleFormSelectsTheForm( )
    {
        FormFilterDisplayForms display = displayWithForms( ID_FORM );
        Map<String, Object> map = display.getFilterDisplayMapValues( requestWithIdForm( null ) );

        assertEquals( ID_FORM, display.getValue( ) );
        assertEquals( ID_FORM, map.get( FormMultiviewFormsNameConstants.FILTER_ID_FORM ) );
    }

    /**
     * All the forms asked with several visible forms: no form is selected
     */
    @Test
    public void testAllFormsWithSeveralFormsSelectsNoForm( )
    {
        FormFilterDisplayForms display = displayWithForms( ID_FORM, ID_OTHER_FORM );
        Map<String, Object> map = display.getFilterDisplayMapValues( requestWithIdForm( FormFilterDisplayForms.DEFAULT_ID_FORM ) );

        assertEquals( FormFilterDisplayForms.DEFAULT_ID_FORM, display.getValue( ) );
        assertTrue( map.isEmpty( ) );
    }

    /**
     * A chosen form is kept, whatever the visible forms
     */
    @Test
    public void testChosenFormIsKept( )
    {
        FormFilterDisplayForms display = displayWithForms( ID_FORM, ID_OTHER_FORM );
        Map<String, Object> map = display.getFilterDisplayMapValues( requestWithIdForm( ID_OTHER_FORM ) );

        assertEquals( ID_OTHER_FORM, display.getValue( ) );
        assertEquals( ID_OTHER_FORM, map.get( FormMultiviewFormsNameConstants.FILTER_ID_FORM ) );
    }
}
