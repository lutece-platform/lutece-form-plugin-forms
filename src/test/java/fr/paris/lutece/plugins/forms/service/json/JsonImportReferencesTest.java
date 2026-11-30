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
package fr.paris.lutece.plugins.forms.service.json;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;

import fr.paris.lutece.plugins.forms.business.CompositeDisplayType;
import fr.paris.lutece.plugins.forms.business.Control;
import fr.paris.lutece.plugins.forms.business.ControlMapping;
import fr.paris.lutece.plugins.forms.business.ControlType;
import fr.paris.lutece.plugins.forms.business.FormDisplay;
import fr.paris.lutece.plugins.forms.business.Question;
import fr.paris.lutece.plugins.forms.business.Step;
import fr.paris.lutece.plugins.forms.exception.FormJsonImportException;
import fr.paris.lutece.test.LuteceTestCase;

/**
 * An imported step may only refer to the objects of its file: a control, a mapping or a display that designates an object of another form is
 * refused before anything is written
 */
public class JsonImportReferencesTest extends LuteceTestCase
{
    private static final int STEP = 10;
    private static final int QUESTION = 20;
    private static final int DISPLAY = 30;
    private static final int CONTROL = 40;
    private static final int OTHER_FORM_OBJECT = 999;

    @Test
    public void testConsistentStepIsAccepted( )
    {
        StepJsonData data = step( );
        data.setControlList( with( data.getControlList( ), control( ControlType.VALIDATION, QUESTION, QUESTION ) ) );
        data.setControlList( with( data.getControlList( ), control( ControlType.CONDITIONAL, DISPLAY, QUESTION ) ) );
        data.setControlMappingList( with( data.getControlMappingList( ), mapping( CONTROL, QUESTION ) ) );

        assertDoesNotThrow( ( ) -> JsonImportReferences.checkStep( data ) );
    }

    @Test
    public void testConditionOnADisplayOfAnotherFormIsRefused( )
    {
        StepJsonData data = step( );
        data.setControlList( with( data.getControlList( ), control( ControlType.CONDITIONAL, OTHER_FORM_OBJECT, QUESTION ) ) );

        assertThrows( FormJsonImportException.class, ( ) -> JsonImportReferences.checkStep( data ) );
    }

    @Test
    public void testTransitionControlInAStepIsRefused( )
    {
        StepJsonData data = step( );
        data.setControlList( with( data.getControlList( ), control( ControlType.TRANSITION, OTHER_FORM_OBJECT, QUESTION ) ) );

        assertThrows( FormJsonImportException.class, ( ) -> JsonImportReferences.checkStep( data ) );
    }

    @Test
    public void testValidationOfAQuestionOfAnotherFormIsRefused( )
    {
        StepJsonData data = step( );
        data.setControlList( with( data.getControlList( ), control( ControlType.VALIDATION, OTHER_FORM_OBJECT, QUESTION ) ) );

        assertThrows( FormJsonImportException.class, ( ) -> JsonImportReferences.checkStep( data ) );
    }

    @Test
    public void testControlOnAQuestionOfAnotherFormIsRefused( )
    {
        StepJsonData data = step( );
        data.setControlList( with( data.getControlList( ), control( ControlType.CONDITIONAL, DISPLAY, OTHER_FORM_OBJECT ) ) );

        assertThrows( FormJsonImportException.class, ( ) -> JsonImportReferences.checkStep( data ) );
    }

    @Test
    public void testMappingOfAnotherControlIsRefused( )
    {
        StepJsonData data = step( );
        data.setControlList( with( data.getControlList( ), control( ControlType.VALIDATION, QUESTION, QUESTION ) ) );
        data.setControlMappingList( with( data.getControlMappingList( ), mapping( OTHER_FORM_OBJECT, QUESTION ) ) );

        assertThrows( FormJsonImportException.class, ( ) -> JsonImportReferences.checkStep( data ) );
    }

    @Test
    public void testQuestionOfAnotherStepIsRefused( )
    {
        StepJsonData data = step( );
        data.getQuestionList( ).get( 0 ).setIdStep( OTHER_FORM_OBJECT );

        assertThrows( FormJsonImportException.class, ( ) -> JsonImportReferences.checkStep( data ) );
    }

    @Test
    public void testDisplayUnderADisplayOfAnotherFormIsRefused( )
    {
        StepJsonData data = step( );
        data.getFormDisplayList( ).get( 0 ).setParentId( OTHER_FORM_OBJECT );

        assertThrows( FormJsonImportException.class, ( ) -> JsonImportReferences.checkStep( data ) );
    }

    private static StepJsonData step( )
    {
        Step step = new Step( );
        step.setId( STEP );

        Question question = new Question( );
        question.setId( QUESTION );
        question.setIdStep( STEP );

        FormDisplay display = new FormDisplay( );
        display.setId( DISPLAY );
        display.setStepId( STEP );
        display.setCompositeId( QUESTION );
        display.setCompositeType( CompositeDisplayType.QUESTION.getLabel( ) );

        StepJsonData data = new StepJsonData( );
        data.setStep( step );
        data.setQuestionList( new ArrayList<>( List.of( question ) ) );
        data.setFormDisplayList( new ArrayList<>( List.of( display ) ) );
        data.setGroupList( new ArrayList<>( ) );
        data.setControlList( new ArrayList<>( ) );
        data.setControlGroupList( new ArrayList<>( ) );
        data.setControlMappingList( new ArrayList<>( ) );

        return data;
    }

    private static <T> List<T> with( List<T> list, T item )
    {
        List<T> listNew = new ArrayList<>( list );
        listNew.add( item );

        return listNew;
    }

    private static Control control( ControlType type, int nIdTarget, int nIdQuestion )
    {
        Control control = new Control( );
        control.setId( CONTROL );
        control.setControlType( type.getLabel( ) );
        control.setIdControlTarget( nIdTarget );
        control.setListIdQuestion( Set.of( nIdQuestion ) );

        return control;
    }

    private static ControlMapping mapping( int nIdControl, int nIdQuestion )
    {
        ControlMapping mapping = new ControlMapping( );
        mapping.setIdControl( nIdControl );
        mapping.setIdQuestion( nIdQuestion );

        return mapping;
    }
}
