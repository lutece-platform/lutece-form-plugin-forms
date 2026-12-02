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

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import fr.paris.lutece.plugins.forms.business.Form;
import fr.paris.lutece.plugins.forms.util.FormsConstants;
import fr.paris.lutece.plugins.genericattributes.business.Entry;
import fr.paris.lutece.plugins.genericattributes.business.EntryHome;
import fr.paris.lutece.plugins.genericattributes.business.EntryType;
import fr.paris.lutece.plugins.genericattributes.business.Field;
import fr.paris.lutece.plugins.genericattributes.business.FieldHome;
import fr.paris.lutece.plugins.genericattributes.service.entrytype.IEntryTypeService;
import fr.paris.lutece.test.LuteceTestCase;

/**
 * The downloadable file of an imported question is kept only when a question of the form copied holds it (G04-1)
 */
public class ImportedFileKeyTest extends LuteceTestCase
{
    private static final int ID_SOURCE_FORM = 876601;
    private static final String KEY = "987650";
    private Entry _entry;
    private Field _field;

    @BeforeEach
    protected void createQuestionWithFile( )
    {
        _entry = new Entry( );
        EntryType entryType = new EntryType( );
        entryType.setIdType( 1 );
        _entry.setEntryType( entryType );
        _entry.setResourceType( Form.RESOURCE_TYPE );
        _entry.setIdResource( ID_SOURCE_FORM );
        EntryHome.create( _entry );
        _field = new Field( );
        _field.setParentEntry( _entry );
        _field.setCode( IEntryTypeService.FIELD_DOWNLOADABLE_FILE );
        _field.setTitle( "file.pdf" );
        _field.setValue( KEY );
        FieldHome.create( _field );
    }

    @AfterEach
    protected void removeQuestion( )
    {
        FieldHome.remove( _field.getIdField( ) );
        EntryHome.remove( _entry.getIdEntry( ) );
    }

    private static Field fileField( String strKey )
    {
        Field field = new Field( );
        field.setCode( IEntryTypeService.FIELD_DOWNLOADABLE_FILE );
        field.setValue( strKey );
        return field;
    }

    @Test
    public void testFileOfTheFormCopiedKept( )
    {
        assertTrue( AbstractFormJsonService.isImportableFileKey( fileField( KEY ), ID_SOURCE_FORM ) );
    }

    @Test
    public void testOtherFileRefused( )
    {
        assertFalse( AbstractFormJsonService.isImportableFileKey( fileField( "987651" ), ID_SOURCE_FORM ) );
        assertFalse( AbstractFormJsonService.isImportableFileKey( fileField( KEY ), ID_SOURCE_FORM + 1 ) );
        assertFalse( AbstractFormJsonService.isImportableFileKey( fileField( KEY ), FormsConstants.DEFAULT_ID_VALUE ) );
        Field upperCase = fileField( "987651" );
        upperCase.setCode( "DOWNLOADABLE_FILE" );
        assertFalse( AbstractFormJsonService.isImportableFileKey( upperCase, ID_SOURCE_FORM ) );
    }

    @Test
    public void testOtherFieldsKept( )
    {
        Field field = new Field( );
        field.setCode( "answer_choice" );
        field.setValue( KEY );
        assertTrue( AbstractFormJsonService.isImportableFileKey( field, FormsConstants.DEFAULT_ID_VALUE ) );
        assertTrue( FieldHome.countByCodeAndValue( IEntryTypeService.FIELD_DOWNLOADABLE_FILE, KEY ) == 1 );
    }
}
