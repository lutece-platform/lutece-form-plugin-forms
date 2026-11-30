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
package fr.paris.lutece.plugins.forms.business;

import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import fr.paris.lutece.plugins.forms.business.form.FormItemSortConfig;
import fr.paris.lutece.test.LuteceTestCase;

/**
 * The sort of the list of forms only accepts the sortable columns: any other attribute name, which comes from the request, is ignored
 */
public class FormListSortTest extends LuteceTestCase
{
    private Form _formA;
    private Form _formB;

    @BeforeEach
    public void createForms( )
    {
        _formA = create( "sorttest_b" );
        _formB = create( "sorttest_a" );
    }

    @AfterEach
    public void removeForms( )
    {
        FormHome.remove( _formA.getId( ) );
        FormHome.remove( _formB.getId( ) );
    }

    @Test
    public void testSortOnSortableColumn( )
    {
        List<Form> listAsc = FormHome.getFormListSorted( new FormItemSortConfig( -1, "title", true ) );
        List<Form> listDesc = FormHome.getFormListSorted( new FormItemSortConfig( -1, "title", false ) );

        assertTrue( indexOf( listAsc, _formB ) < indexOf( listAsc, _formA ) );
        assertTrue( indexOf( listDesc, _formA ) < indexOf( listDesc, _formB ) );
    }

    @Test
    public void testExpressionIsNotWrittenIntoTheQuery( )
    {
        // an expression or an unknown column would fail or change the order if it reached the SQL query
        for ( String strAttribute : new String [ ] {
                "-id_form", "(CASE WHEN 1=1 THEN id_form ELSE title END)", "unknown_column", "title; DROP TABLE forms_form", "TITLE"
        } )
        {
            List<Form> list = FormHome.getFormListSorted( new FormItemSortConfig( -1, strAttribute, false ) );

            assertTrue( indexOf( list, _formA ) >= 0 && indexOf( list, _formB ) >= 0, strAttribute );
            assertTrue( indexOf( list, _formA ) < indexOf( list, _formB ), strAttribute );
        }
    }

    private static Form create( String strTitle )
    {
        Form form = new Form( );
        form.setTitle( strTitle );
        form.setDescription( strTitle );
        form.setBreadcrumbName( "forms.horizontalBreadcrumb" );
        FormHome.create( form );

        return form;
    }

    private static int indexOf( List<Form> list, Form form )
    {
        for ( int i = 0; i < list.size( ); i++ )
        {
            if ( list.get( i ).getId( ) == form.getId( ) )
            {
                return i;
            }
        }

        return -1;
    }
}
