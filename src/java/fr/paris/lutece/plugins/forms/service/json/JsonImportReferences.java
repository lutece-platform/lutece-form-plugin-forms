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

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.ToIntFunction;
import java.util.stream.Collectors;

import org.apache.commons.lang3.math.NumberUtils;

import fr.paris.lutece.plugins.forms.business.CompositeDisplayType;
import fr.paris.lutece.plugins.forms.business.Control;
import fr.paris.lutece.plugins.forms.business.ControlGroup;
import fr.paris.lutece.plugins.forms.business.ControlMapping;
import fr.paris.lutece.plugins.forms.business.ControlType;
import fr.paris.lutece.plugins.forms.business.FormDisplay;
import fr.paris.lutece.plugins.forms.business.Group;
import fr.paris.lutece.plugins.forms.business.Question;
import fr.paris.lutece.plugins.forms.business.Step;
import fr.paris.lutece.plugins.forms.business.Transition;
import fr.paris.lutece.plugins.forms.business.export.FormExportConfig;
import fr.paris.lutece.plugins.forms.exception.FormJsonImportException;

/**
 * Checks, before anything is written, that every identifier an imported file refers to designates an object of the same file. The import gives
 * new identifiers to the objects of the file only: an identifier that is not in the file would stay as is and designate an object of another form
 * (a question, a display, a transition, a step), on which the user importing the file may have no right.
 */
final class JsonImportReferences
{
    private static final String MESSAGE = "Forms : the JSON data refers to an object that is not in the file: ";

    private JsonImportReferences( )
    {
    }

    /**
     * Checks the references of an imported step
     *
     * @param data
     *            the data of the step
     * @throws FormJsonImportException
     *             if an identifier does not designate an object of the file
     */
    static void checkStep( StepJsonData data )
    {
        checkReferences( Collections.singletonList( data.getStep( ) ), data.getGroupList( ), Collections.emptyList( ), data.getQuestionList( ),
                data.getFormDisplayList( ), data.getControlList( ), data.getControlMappingList( ), data.getControlGroupList( ),
                Collections.emptyList( ), Collections.emptySet( ) );
    }

    /**
     * Checks the references of an imported form
     *
     * @param data
     *            the data of the form
     * @throws FormJsonImportException
     *             if an identifier does not designate an object of the file
     */
    static void checkForm( FormJsonData data )
    {
        checkReferences( data.getStepList( ), data.getGroupList( ), data.getTransitionList( ), data.getQuestionList( ), data.getFormDisplayList( ),
                data.getControlList( ), data.getControlMappingList( ), data.getControlGroupList( ), data.getFormExportConfigList( ), Collections.emptySet( ) );
    }

    /**
     * Leaves out the controls that would point at an object that is not imported: a question that is neither in the data nor in the form imported
     * into, a target or a group of controls that is not in the data. The import then goes through, and the caller reports what was left out.
     *
     * @param listControls
     *            the controls, the ones left out are removed from it
     * @param listMappings
     *            the control mappings, those of the controls left out are removed from it
     * @param listControlGroups
     *            the groups of controls, those no control uses any more are removed from it
     * @param listQuestions
     *            the questions of the data
     * @param listDisplays
     *            the displays of the data
     * @param listTransitions
     *            the transitions of the data
     * @param setQuestionsOfForm
     *            the questions already in the form imported into, which a condition copied within its form may keep
     * @return the controls left out
     */
    static List<Control> pruneControls( List<Control> listControls, List<ControlMapping> listMappings, List<ControlGroup> listControlGroups,
            List<Question> listQuestions, List<FormDisplay> listDisplays, List<Transition> listTransitions, Set<Integer> setQuestionsOfForm )
    {
        Set<Integer> setQuestions = ids( orEmpty( listQuestions ), Question::getId );
        Set<Integer> setDisplays = ids( orEmpty( listDisplays ), FormDisplay::getId );
        Set<Integer> setTransitions = ids( orEmpty( listTransitions ), Transition::getId );
        Set<Integer> setControlGroups = ids( orEmpty( listControlGroups ), ControlGroup::getId );
        Set<Integer> setKnownQuestions = new HashSet<>( setQuestions );
        setKnownQuestions.addAll( orEmpty( setQuestionsOfForm ) );

        List<Control> listLeftOut = new ArrayList<>( );

        for ( Control control : listControls )
        {
            boolean bKept = targetsOf( control, setQuestions, setDisplays, setTransitions ).contains( control.getIdControlTarget( ) )
                    && setKnownQuestions.containsAll( orEmpty( control.getListIdQuestion( ) ) )
                    && ( control.getIdControlGroup( ) == 0 || setControlGroups.contains( control.getIdControlGroup( ) ) )
                    && orEmpty( listMappings ).stream( ).filter( mapping -> mapping.getIdControl( ) == control.getId( ) )
                            .allMatch( mapping -> setKnownQuestions.contains( mapping.getIdQuestion( ) ) );

            if ( !bKept )
            {
                listLeftOut.add( control );
            }
        }

        Set<Integer> setLeftOut = ids( listLeftOut, Control::getId );
        listControls.removeIf( control -> setLeftOut.contains( control.getId( ) ) );

        if ( listMappings != null )
        {
            listMappings.removeIf( mapping -> setLeftOut.contains( mapping.getIdControl( ) ) );
        }

        if ( listControlGroups != null )
        {
            Set<Integer> setGroupsUsed = listControls.stream( ).map( Control::getIdControlGroup ).collect( Collectors.toSet( ) );
            listControlGroups.removeIf( group -> !setGroupsUsed.contains( group.getId( ) ) );
        }

        return listLeftOut;
    }

    /**
     * Leaves out the export columns of a question that is not imported
     *
     * @param listExportConfigs
     *            the export columns, the ones left out are removed from it
     * @param listQuestions
     *            the questions of the data
     * @return the number of columns left out
     */
    static int pruneExportConfigs( List<FormExportConfig> listExportConfigs, List<Question> listQuestions )
    {
        if ( listExportConfigs == null )
        {
            return 0;
        }

        Set<Integer> setQuestions = ids( orEmpty( listQuestions ), Question::getId );
        int nSize = listExportConfigs.size( );
        listExportConfigs.removeIf( config -> {
            int nIdQuestion = NumberUtils.toInt( config.getField( ), -1 );
            return nIdQuestion != -1 && !setQuestions.contains( nIdQuestion );
        } );

        return nSize - listExportConfigs.size( );
    }

    /**
     * Checks the references of the data, once the controls and export columns that point outside it are left out
     */
    static void checkReferences( List<Step> listSteps, List<Group> listGroups, List<Transition> listTransitions, List<Question> listQuestions,
            List<FormDisplay> listDisplays, List<Control> listControls, List<ControlMapping> listMappings, List<ControlGroup> listControlGroups,
            List<FormExportConfig> listExportConfigs, Set<Integer> setQuestionsOfForm )
    {
        listGroups = orEmpty( listGroups );
        listTransitions = orEmpty( listTransitions );
        listQuestions = orEmpty( listQuestions );
        listDisplays = orEmpty( listDisplays );
        listControls = orEmpty( listControls );
        listMappings = orEmpty( listMappings );
        listControlGroups = orEmpty( listControlGroups );
        listExportConfigs = orEmpty( listExportConfigs );

        Set<Integer> setSteps = ids( listSteps, Step::getId );
        Set<Integer> setGroups = ids( listGroups, Group::getId );
        Set<Integer> setTransitions = ids( listTransitions, Transition::getId );
        Set<Integer> setQuestions = ids( listQuestions, Question::getId );
        Set<Integer> setDisplays = ids( listDisplays, FormDisplay::getId );
        Set<Integer> setControls = ids( listControls, Control::getId );
        Set<Integer> setControlGroups = ids( listControlGroups, ControlGroup::getId );
        // a condition copied within its form may keep a question of another step of that form
        Set<Integer> setKnownQuestions = new HashSet<>( setQuestions );
        setKnownQuestions.addAll( orEmpty( setQuestionsOfForm ) );

        for ( Group group : listGroups )
        {
            require( setSteps, group.getIdStep( ), "step of a group" );
        }

        for ( Question question : listQuestions )
        {
            require( setSteps, question.getIdStep( ), "step of a question" );
        }

        for ( Transition transition : listTransitions )
        {
            require( setSteps, transition.getFromStep( ), "step of a transition" );
            require( setSteps, transition.getNextStep( ), "step of a transition" );
        }

        for ( FormDisplay display : listDisplays )
        {
            require( setSteps, display.getStepId( ), "step of a display" );

            if ( display.getParentId( ) > 0 )
            {
                require( setDisplays, display.getParentId( ), "parent of a display" );
            }

            if ( CompositeDisplayType.QUESTION.getLabel( ).equals( display.getCompositeType( ) ) )
            {
                require( setQuestions, display.getCompositeId( ), "question of a display" );
            }
            else
                if ( CompositeDisplayType.GROUP.getLabel( ).equals( display.getCompositeType( ) ) )
                {
                    require( setGroups, display.getCompositeId( ), "group of a display" );
                }
                else
                {
                    throw new FormJsonImportException( MESSAGE + "type of a display" );
                }
        }

        for ( Control control : listControls )
        {
            require( targetsOf( control, setQuestions, setDisplays, setTransitions ), control.getIdControlTarget( ), "target of a control" );

            for ( Integer nIdQuestion : orEmpty( control.getListIdQuestion( ) ) )
            {
                require( setKnownQuestions, nIdQuestion, "question of a control" );
            }

            if ( control.getIdControlGroup( ) != 0 )
            {
                require( setControlGroups, control.getIdControlGroup( ), "group of a control" );
            }
        }

        for ( ControlMapping mapping : listMappings )
        {
            require( setControls, mapping.getIdControl( ), "control of a mapping" );
            require( setKnownQuestions, mapping.getIdQuestion( ), "question of a mapping" );
        }

        for ( FormExportConfig config : listExportConfigs )
        {
            int nIdQuestion = NumberUtils.toInt( config.getField( ), -1 );

            if ( nIdQuestion != -1 )
            {
                require( setQuestions, nIdQuestion, "question of an export column" );
            }
        }
    }

    /**
     * @return the objects of the file a control of this type can target: the questions for a validation, the displays for a condition, the
     *         transitions for a transition (none in a step file)
     */
    private static Set<Integer> targetsOf( Control control, Set<Integer> setQuestions, Set<Integer> setDisplays, Set<Integer> setTransitions )
    {
        if ( ControlType.VALIDATION.getLabel( ).equals( control.getControlType( ) ) )
        {
            return setQuestions;
        }

        if ( ControlType.CONDITIONAL.getLabel( ).equals( control.getControlType( ) ) )
        {
            return setDisplays;
        }

        if ( ControlType.TRANSITION.getLabel( ).equals( control.getControlType( ) ) )
        {
            return setTransitions;
        }

        return Collections.emptySet( );
    }

    private static void require( Set<Integer> setIds, Integer nId, String strWhat )
    {
        if ( nId == null || !setIds.contains( nId ) )
        {
            throw new FormJsonImportException( MESSAGE + strWhat );
        }
    }

    private static <T> List<T> orEmpty( List<T> list )
    {
        return ( list == null ) ? Collections.emptyList( ) : list;
    }

    private static <T> Set<T> orEmpty( Set<T> set )
    {
        return ( set == null ) ? Collections.emptySet( ) : set;
    }

    private static <T> Set<Integer> ids( Collection<T> collection, ToIntFunction<T> id )
    {
        return collection.stream( ).map( id::applyAsInt ).collect( Collectors.toSet( ) );
    }
}
