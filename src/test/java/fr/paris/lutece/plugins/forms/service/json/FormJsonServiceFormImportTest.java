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
package fr.paris.lutece.plugins.forms.service.json;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Locale;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;

import fr.paris.lutece.plugins.forms.business.Form;
import fr.paris.lutece.plugins.forms.business.FormHome;
import fr.paris.lutece.plugins.forms.business.FormCategoryHome;
import fr.paris.lutece.plugins.forms.business.FormCategory;
import fr.paris.lutece.plugins.forms.business.FormMessage;
import fr.paris.lutece.plugins.forms.business.FormMessageHome;
import fr.paris.lutece.plugins.forms.exception.FormJsonImportException;
import fr.paris.lutece.plugins.forms.util.FormsConstants;
import fr.paris.lutece.test.LuteceTestCase;
import jakarta.inject.Inject;

/**
 * Import of a form from invalid JSON data
 */
public class FormJsonServiceFormImportTest extends LuteceTestCase
{
    @Inject
    private FormJsonService _formJsonService;
    private Form _form;

    /**
     * Creates a form with its messages
     */
    @BeforeEach
    protected void createForm( )
    {
        _form = new Form( );
        _form.setTitle( "FormJsonServiceFormImportTest" );
        _form.setBreadcrumbName( "forms.horizontalBreadcrumb" );
        FormHome.create( _form );

        FormMessage formMessage = new FormMessage( );
        formMessage.setIdForm( _form.getId( ) );
        FormMessageHome.create( formMessage );
    }

    /**
     * Removes the form and its messages
     */
    @AfterEach
    protected void removeForm( )
    {
        FormMessageHome.removeByForm( _form.getId( ) );
        FormHome.remove( _form.getId( ) );
    }

    /**
     * JSON data without the key "form" is refused and creates no form
     */
    @Test
    public void testImportWithoutFormIsRefused( )
    {
        int nFormCount = FormHome.getFormList( ).size( );

        assertThrows( FormJsonImportException.class, ( ) -> _formJsonService.jsonImportForm( "{}", Locale.FRENCH ) );
        assertEquals( nFormCount, FormHome.getFormList( ).size( ) );
    }

    /**
     * The export of a form without the key "formMessage" is refused and creates no form
     *
     * @throws Exception
     *             if the form cannot be exported
     */
    @Test
    public void testImportWithoutFormMessageIsRefused( ) throws Exception
    {
        ObjectMapper mapper = new ObjectMapper( );
        ObjectNode json = (ObjectNode) mapper.readTree( _formJsonService.jsonExportForm( _form.getId( ) ) );
        json.remove( "formMessage" );
        String strJson = mapper.writeValueAsString( json );
        int nFormCount = FormHome.getFormList( ).size( );

        assertThrows( FormJsonImportException.class, ( ) -> _formJsonService.jsonImportForm( strJson, Locale.FRENCH ) );
        assertEquals( nFormCount, FormHome.getFormList( ).size( ) );
    }

    /**
     * Two categories may share a code: the copy of a form stays in the category of its source
     *
     * @throws Exception
     *             if the form cannot be exported
     */
    @Test
    public void testCopyKeepsTheCategoryOfItsSource( ) throws Exception
    {
        FormCategory categoryA = createCategory( "FormJsonServiceFormImportTest", "A" );
        FormCategory categoryB = createCategory( "FormJsonServiceFormImportTest", "B" );
        _form.setIdCategory( categoryB.getId( ) );
        FormHome.update( _form );
        int nIdCopy = -1;
        try
        {
            ImportReport report = new ImportReport( Locale.ENGLISH );
            _formJsonService.jsonImportForm( _formJsonService.jsonExportForm( _form.getId( ) ), _form.getId( ), report );
            nIdCopy = lastFormId( );

            assertEquals( categoryB.getId( ), FormHome.findByPrimaryKey( nIdCopy ).getIdCategory( ) );
            assertEquals( List.of( ), report.getMessages( ) );
        }
        finally
        {
            removeForm( nIdCopy );
            FormCategoryHome.remove( categoryA.getId( ) );
            FormCategoryHome.remove( categoryB.getId( ) );
        }
    }

    /**
     * A form whose category and workflow do not exist here is imported all the same, and the report says what to set again
     *
     * @throws Exception
     *             if the form cannot be exported
     */
    @Test
    public void testImportReportsWhatItCannotCarry( ) throws Exception
    {
        FormCategory category = createCategory( "FormJsonServiceFormImportTest gone", "Gone" );
        _form.setIdCategory( category.getId( ) );
        _form.setIdWorkflow( 1 );
        FormHome.update( _form );
        String strJson = _formJsonService.jsonExportForm( _form.getId( ) );
        _form.setIdCategory( 0 );
        FormHome.update( _form );
        FormCategoryHome.remove( category.getId( ) );
        int nIdImported = -1;
        try
        {
            ImportReport report = new ImportReport( Locale.ENGLISH );
            _formJsonService.jsonImportForm( strJson, FormsConstants.DEFAULT_ID_VALUE, report );
            nIdImported = lastFormId( );

            Form imported = FormHome.findByPrimaryKey( nIdImported );
            assertEquals( 0, imported.getIdCategory( ) );
            assertEquals( 0, imported.getIdWorkflow( ) );
            assertEquals( 2, report.getMessages( ).size( ), report.getMessages( ).toString( ) );
            assertTrue( report.getMessages( ).stream( ).anyMatch( strMessage -> strMessage.contains( "Gone" ) ), report.getMessages( ).toString( ) );
        }
        finally
        {
            removeForm( nIdImported );
        }
    }

    private static FormCategory createCategory( String strCode, String strName )
    {
        FormCategory category = new FormCategory( );
        category.setCode( strCode );
        category.setName( strName );
        return FormCategoryHome.create( category );
    }

    private static int lastFormId( )
    {
        return FormHome.getFormList( ).stream( ).mapToInt( Form::getId ).max( ).orElse( -1 );
    }

    private static void removeForm( int nIdForm )
    {
        if ( nIdForm > 0 )
        {
            FormMessageHome.removeByForm( nIdForm );
            FormHome.remove( nIdForm );
        }
    }
}
