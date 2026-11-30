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

import java.util.Locale;
import java.util.Set;

import org.junit.jupiter.api.Test;

import fr.paris.lutece.plugins.forms.business.Form;
import fr.paris.lutece.plugins.forms.business.Step;
import fr.paris.lutece.portal.business.file.File;
import fr.paris.lutece.test.LuteceTestCase;
import fr.paris.lutece.test.mocks.MockHttpServletRequest;
import fr.paris.lutece.util.bean.BeanUtil;

/**
 * Populating a loaded bean with the editable fields only: an identifier, the identifier of the parent or a nested object posted in the request is
 * ignored, whatever its alias
 */
public class EditableFieldsRequestTest extends LuteceTestCase
{
    private static final Set<String> STEP_FIELDS = Set.of( "title", "description", "initial", "final", "titleDisplayed", "layout" );

    @Test
    public void testStepKeepsItsIdAndItsForm( )
    {
        Step step = new Step( );
        step.setId( 10 );
        step.setIdForm( 1 );

        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.addParameter( "id", "20" );
        request.addParameter( "id_step", "20" );
        request.addParameter( "id_form", "2" );
        request.addParameter( "idForm", "2" );
        request.addParameter( "id_Form", "2" );
        request.addParameter( "id__form", "2" );
        request.addParameter( "title", "modified" );
        request.addParameter( "initial", "true" );

        BeanUtil.populate( step, new EditableFieldsRequest( request, STEP_FIELDS ), Locale.FRENCH );

        assertEquals( 10, step.getId( ) );
        assertEquals( 1, step.getIdForm( ) );
        assertEquals( "modified", step.getTitle( ) );
        assertTrue( step.isInitial( ) );
    }

    @Test
    public void testFormKeepsItsIdAndItsLogo( )
    {
        Form form = new Form( );
        form.setId( 10 );
        File logo = new File( );
        logo.setIdFile( 100 );
        form.setLogo( logo );

        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.addParameter( "id", "20" );
        request.addParameter( "logo.idFile", "200" );
        request.addParameter( "logo.id_file", "200" );
        request.addParameter( "title", "modified" );
        request.addParameter( "id_category", "3" );

        BeanUtil.populate( form, new EditableFieldsRequest( request, Set.of( "title", "idCategory" ) ), Locale.FRENCH );

        assertEquals( 10, form.getId( ) );
        assertEquals( 100, form.getLogo( ).getIdFile( ) );
        assertEquals( "modified", form.getTitle( ) );
        assertEquals( 3, form.getIdCategory( ) );
    }

    @Test
    public void testOnlyEditableParametersAreShown( )
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.addParameter( "id", "20" );
        request.addParameter( "title", "t" );

        EditableFieldsRequest editable = new EditableFieldsRequest( request, Set.of( "title" ) );

        assertNull( editable.getParameter( "id" ) );
        assertEquals( "t", editable.getParameter( "title" ) );
        assertEquals( Set.of( "title" ), editable.getParameterMap( ).keySet( ) );
    }
}
