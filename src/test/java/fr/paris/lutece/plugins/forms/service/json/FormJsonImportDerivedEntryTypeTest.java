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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;

import fr.paris.lutece.plugins.forms.business.CompositeDisplayType;
import fr.paris.lutece.plugins.forms.business.Form;
import fr.paris.lutece.plugins.forms.business.FormDisplay;
import fr.paris.lutece.plugins.forms.business.FormDisplayHome;
import fr.paris.lutece.plugins.forms.business.FormHome;
import fr.paris.lutece.plugins.forms.business.FormMessage;
import fr.paris.lutece.plugins.forms.business.FormMessageHome;
import fr.paris.lutece.plugins.forms.business.Question;
import fr.paris.lutece.plugins.forms.business.QuestionHome;
import fr.paris.lutece.plugins.forms.business.Step;
import fr.paris.lutece.plugins.forms.business.StepHome;
import fr.paris.lutece.plugins.forms.service.FormsPlugin;
import fr.paris.lutece.plugins.forms.util.FormsConstants;
import fr.paris.lutece.plugins.genericattributes.business.Entry;
import fr.paris.lutece.plugins.genericattributes.business.EntryHome;
import fr.paris.lutece.plugins.genericattributes.business.EntryType;
import fr.paris.lutece.plugins.genericattributes.business.EntryTypeHome;
import fr.paris.lutece.test.LuteceTestCase;
import jakarta.inject.Inject;

/**
 * Import of a form whose question uses a derived entry type (a short text with a regular expression) that does not exist on this instance, from an
 * export that carries no plugin on the entry type (the exports made before LUT-36410)
 */
public class FormJsonImportDerivedEntryTypeTest extends LuteceTestCase
{
    private static final String BEAN_ENTRY_TYPE_TEXT = "forms.entryTypeText";
    // an identifier and a regular expression that no entry type of this instance has
    private static final int ID_TYPE_ELSEWHERE = 1999999;
    private static final String REGEX_ELSEWHERE = "^[0-9]{5}-FormJsonImportDerivedEntryTypeTest$";
    private static final String TITLE_DERIVED = "Postal code FormJsonImportDerivedEntryTypeTest";

    @Inject
    private FormJsonService _formJsonService;

    private Form _form;
    private EntryType _base;
    private EntryType _derived;
    private Set<Integer> _setFormsBefore;
    private final List<Integer> _listEntryTypesBefore = new ArrayList<>( );

    @BeforeEach
    protected void createForm( )
    {
        _setFormsBefore = FormHome.getFormList( ).stream( ).map( Form::getId ).collect( Collectors.toSet( ) );
        EntryTypeHome.getList( FormsPlugin.PLUGIN_NAME ).forEach( entryType -> _listEntryTypesBefore.add( entryType.getIdType( ) ) );
        _base = EntryTypeHome.getList( FormsPlugin.PLUGIN_NAME ).stream( )
                .filter( entryType -> !entryType.isDerived( ) && BEAN_ENTRY_TYPE_TEXT.equals( entryType.getBeanName( ) ) ).findFirst( ).orElseThrow( );

        // the derived entry type of the instance the form is exported from
        EntryType derived = new EntryType( );
        derived.setTitle( TITLE_DERIVED );
        derived.setBeanName( _base.getBeanName( ) );
        derived.setIconName( _base.getIconName( ) );
        derived.setGroup( false );
        derived.setComment( false );
        derived.setMyLuteceUser( false );
        derived.setPlugin( FormsPlugin.PLUGIN_NAME );
        derived.setIdTypeParent( _base.getIdType( ) );
        derived.setRegexPattern( "^[0-9]{5}$" );
        _derived = EntryTypeHome.create( derived );
        _listEntryTypesBefore.add( _derived.getIdType( ) );

        _form = new Form( );
        _form.setTitle( "FormJsonImportDerivedEntryTypeTest" );
        _form.setBreadcrumbName( "forms.horizontalBreadcrumb" );
        FormHome.create( _form );
        FormMessage formMessage = new FormMessage( );
        formMessage.setIdForm( _form.getId( ) );
        formMessage.setEndMessageDisplay( false );
        formMessage.setEndMessage( "" );
        FormMessageHome.create( formMessage );

        Step step = new Step( );
        step.setTitle( "Step" );
        step.setDescription( "" );
        step.setIdForm( _form.getId( ) );
        step.setInitial( true );
        step.setFinal( true );
        StepHome.create( step );

        Entry entry = new Entry( );
        entry.setEntryType( _derived );
        entry.setTitle( "Postal code" );
        entry.setResourceType( Form.RESOURCE_TYPE );
        entry.setIdResource( _form.getId( ) );
        EntryHome.create( entry );

        Question question = new Question( );
        question.setTitle( "Postal code" );
        question.setCode( "postal_code" );
        question.setColumnTitle( "Postal code" );
        question.setIdEntry( entry.getIdEntry( ) );
        question.setIdStep( step.getId( ) );
        QuestionHome.create( question );

        FormDisplay display = new FormDisplay( );
        display.setFormId( _form.getId( ) );
        display.setStepId( step.getId( ) );
        display.setCompositeId( question.getId( ) );
        display.setCompositeType( CompositeDisplayType.QUESTION.getLabel( ) );
        display.setParentId( 0 );
        display.setDisplayOrder( 1 );
        FormDisplayHome.create( display );
    }

    @AfterEach
    protected void removeForms( )
    {
        for ( Form form : FormHome.getFormList( ) )
        {
            if ( !_setFormsBefore.contains( form.getId( ) ) )
            {
                removeForm( form.getId( ) );
            }
        }
        for ( EntryType entryType : EntryTypeHome.getList( FormsPlugin.PLUGIN_NAME ) )
        {
            if ( entryType.isDerived( ) && ( entryType.getIdType( ) == _derived.getIdType( ) || !_listEntryTypesBefore.contains( entryType.getIdType( ) ) ) )
            {
                EntryTypeHome.remove( entryType.getIdType( ) );
            }
        }
    }

    /**
     * The derived entry type missing here is created in the forms (same parent, regular expression and error message) and the question uses it
     *
     * @throws Exception
     *             if the JSON cannot be read
     */
    @Test
    public void testImportOfAnExportWithoutPluginCreatesTheMissingDerivedEntryType( ) throws Exception
    {
        String strJson = exportedElsewhereWithoutPlugin( );

        ImportReport report = new ImportReport( Locale.ENGLISH );
        _formJsonService.jsonImportForm( strJson, FormsConstants.DEFAULT_ID_VALUE, report );

        int nIdImported = FormHome.getFormList( ).stream( ).mapToInt( Form::getId ).filter( nId -> nId != _form.getId( ) && !_setFormsBefore.contains( nId ) )
                .max( ).orElseThrow( );
        assertEquals( nIdImported, report.getIdForm( ), "the report gives the id of the form created" );
        List<Question> listQuestions = QuestionHome.getListQuestionByIdForm( nIdImported );
        assertEquals( 1, listQuestions.size( ) );
        EntryType entryType = EntryTypeHome.findByPrimaryKey( listQuestions.get( 0 ).getEntry( ).getEntryType( ).getIdType( ) );

        assertNotEquals( ID_TYPE_ELSEWHERE, entryType.getIdType( ) );
        assertFalse( _listEntryTypesBefore.contains( entryType.getIdType( ) ), "a new derived entry type is created" );
        assertTrue( entryType.isDerived( ) );
        assertEquals( FormsPlugin.PLUGIN_NAME, entryType.getPlugin( ) );
        assertEquals( _base.getIdType( ), entryType.getIdTypeParent( ) );
        assertEquals( REGEX_ELSEWHERE, entryType.getRegexPattern( ) );
        assertEquals( BEAN_ENTRY_TYPE_TEXT, entryType.getBeanName( ) );
    }

    /**
     * The same export imported twice reuses the derived entry type created by the first import
     *
     * @throws Exception
     *             if the JSON cannot be read
     */
    @Test
    public void testSecondImportReusesTheCreatedDerivedEntryType( ) throws Exception
    {
        String strJson = exportedElsewhereWithoutPlugin( );

        _formJsonService.jsonImportForm( strJson, FormsConstants.DEFAULT_ID_VALUE, new ImportReport( Locale.ENGLISH ) );
        _formJsonService.jsonImportForm( strJson, FormsConstants.DEFAULT_ID_VALUE, new ImportReport( Locale.ENGLISH ) );

        Set<Integer> setTypes = FormHome.getFormList( ).stream( ).map( Form::getId ).filter( nId -> nId != _form.getId( ) && !_setFormsBefore.contains( nId ) )
                .flatMap( nId -> QuestionHome.getListQuestionByIdForm( nId ).stream( ) ).map( question -> question.getEntry( ).getEntryType( ).getIdType( ) )
                .collect( Collectors.toSet( ) );
        assertEquals( 1, setTypes.size( ), setTypes.toString( ) );
        assertEquals( 1, EntryTypeHome.getList( FormsPlugin.PLUGIN_NAME ).stream( ).filter( entryType -> REGEX_ELSEWHERE.equals( entryType.getRegexPattern( ) ) )
                .count( ) );
    }

    /**
     * The export of the form, as made on another instance before LUT-36410: the entry type of the question has another identifier, a regular expression
     * unknown here and no plugin
     *
     * @return the JSON
     * @throws Exception
     *             if the JSON cannot be read
     */
    private String exportedElsewhereWithoutPlugin( ) throws Exception
    {
        ObjectMapper mapper = new ObjectMapper( );
        JsonNode root = mapper.readTree( _formJsonService.jsonExportForm( _form.getId( ) ) );
        List<JsonNode> listEntryTypes = root.findValues( "entryType" );
        assertEquals( 1, listEntryTypes.size( ), root.toString( ) );
        ObjectNode entryType = (ObjectNode) listEntryTypes.get( 0 );
        assertTrue( entryType.has( "plugin" ), entryType.toString( ) );
        entryType.putNull( "plugin" );
        entryType.put( "idType", ID_TYPE_ELSEWHERE );
        entryType.put( "regexPattern", REGEX_ELSEWHERE );
        return mapper.writeValueAsString( root );
    }

    private static void removeForm( int nIdForm )
    {
        FormDisplayHome.getFormDisplayByForm( nIdForm ).forEach( display -> FormDisplayHome.remove( display.getId( ) ) );
        for ( Question question : QuestionHome.getListQuestionByIdForm( nIdForm ) )
        {
            EntryHome.remove( question.getIdEntry( ) );
            QuestionHome.remove( question.getId( ) );
        }
        StepHome.getStepsListByForm( nIdForm ).forEach( step -> StepHome.remove( step.getId( ) ) );
        FormMessageHome.removeByForm( nIdForm );
        FormHome.remove( nIdForm );
    }
}
