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
package fr.paris.lutece.plugins.forms.business.export;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.stream.Collectors;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import fr.paris.lutece.plugins.forms.business.Form;
import fr.paris.lutece.plugins.forms.business.FormHome;
import fr.paris.lutece.test.LuteceTestCase;

/**
 * Removal of the export entries of a question
 */
public class FormExportConfigRemoveByQuestionTest extends LuteceTestCase
{
    private Form _form;
    private Form _formOther;

    @BeforeEach
    protected void createForms( )
    {
        _form = createForm( "FormExportConfigRemoveByQuestionTest" );
        _formOther = createForm( "FormExportConfigRemoveByQuestionTest other" );
        createConfig( _form, "form_name", 1 );
        createConfig( _form, "12", 2 );
        createConfig( _form, "13", 3 );
        createConfig( _formOther, "12", 1 );
    }

    @AfterEach
    protected void removeForms( )
    {
        FormExportConfigHome.removeByForm( _form.getId( ) );
        FormExportConfigHome.removeByForm( _formOther.getId( ) );
        FormHome.remove( _form.getId( ) );
        FormHome.remove( _formOther.getId( ) );
    }

    /**
     * The entry of the question goes, the others are renumbered without a gap, and another form keeps its own entry for the same identifier
     */
    @Test
    public void testRemoveByQuestion( )
    {
        FormExportConfigHome.removeByQuestion( _form.getId( ), 12 );

        assertEquals( List.of( "form_name:1", "13:2" ), describe( _form ) );
        assertEquals( List.of( "12:1" ), describe( _formOther ) );
    }

    /**
     * A question without entry leaves the configuration as it is
     */
    @Test
    public void testRemoveByQuestionWithoutEntry( )
    {
        FormExportConfigHome.removeByQuestion( _form.getId( ), 99 );

        assertEquals( List.of( "form_name:1", "12:2", "13:3" ), describe( _form ) );
    }

    private static List<String> describe( Form form )
    {
        return FormExportConfigHome.findByForm( form.getId( ) ).stream( ).sorted( ( a, b ) -> Integer.compare( a.getOrder( ), b.getOrder( ) ) )
                .map( config -> config.getField( ) + ":" + config.getOrder( ) ).collect( Collectors.toList( ) );
    }

    private static Form createForm( String strTitle )
    {
        Form form = new Form( );
        form.setTitle( strTitle );
        form.setBreadcrumbName( "forms.horizontalBreadcrumb" );
        FormHome.create( form );
        return form;
    }

    private static void createConfig( Form form, String strField, int nOrder )
    {
        FormExportConfig config = new FormExportConfig( );
        config.setIdForm( form.getId( ) );
        config.setField( strField );
        config.setOrder( nOrder );
        FormExportConfigHome.create( config );
    }
}
