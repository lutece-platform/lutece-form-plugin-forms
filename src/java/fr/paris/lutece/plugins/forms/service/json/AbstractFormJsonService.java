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

import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import fr.paris.lutece.plugins.forms.util.FormsEntryUtils;
import fr.paris.lutece.plugins.forms.util.FormsConstants;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import fr.paris.lutece.plugins.genericattributes.service.entrytype.IEntryTypeService;
import fr.paris.lutece.plugins.genericattributes.business.FieldHome;
import fr.paris.lutece.plugins.forms.business.ControlGroup;
import fr.paris.lutece.plugins.forms.business.ControlGroupHome;
import fr.paris.lutece.plugins.forms.service.EntryServiceManager;
import fr.paris.lutece.plugins.forms.service.FormsPlugin;
import fr.paris.lutece.plugins.forms.validation.IValidator;
import org.apache.commons.collections.CollectionUtils;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.math.NumberUtils;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.module.SimpleModule;

import fr.paris.lutece.plugins.forms.business.CompositeDisplayType;
import fr.paris.lutece.plugins.forms.business.Control;
import fr.paris.lutece.plugins.forms.business.ControlMapping;
import fr.paris.lutece.plugins.forms.business.ControlType;
import fr.paris.lutece.plugins.forms.business.Form;
import fr.paris.lutece.plugins.forms.business.FormDisplay;
import fr.paris.lutece.plugins.forms.business.Group;
import fr.paris.lutece.plugins.forms.business.Question;
import fr.paris.lutece.plugins.forms.business.Step;
import fr.paris.lutece.plugins.forms.business.StepHome;
import fr.paris.lutece.plugins.forms.business.Transition;
import fr.paris.lutece.plugins.forms.business.export.FormExportConfig;
import fr.paris.lutece.plugins.forms.exception.FormJsonImportException;
import fr.paris.lutece.plugins.forms.service.IFormDatabaseService;
import fr.paris.lutece.plugins.genericattributes.business.Entry;
import fr.paris.lutece.plugins.genericattributes.business.Field;
import fr.paris.lutece.plugins.genericattributes.business.IMapProvider;
import fr.paris.lutece.plugins.genericattributes.service.entrytype.DerivedEntryTypeService;
import fr.paris.lutece.plugins.referencelist.business.ReferenceItem;
import fr.paris.lutece.plugins.referencelist.business.ReferenceItemHome;
import fr.paris.lutece.portal.service.i18n.I18nService;
import jakarta.enterprise.inject.spi.CDI;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;

public abstract class AbstractFormJsonService
{
    private static final Logger LOGGER = LogManager.getLogger( );
    @Inject
    private EntryServiceManager _entryServiceManager;

    private static final String PROPERTY_COPY_STEP_TITLE = "forms.copyStep.title";
    /** {0} what the condition applies to, {1} the condition as it was in the exported form */
    protected static final String MESSAGE_IMPORT_CONDITION_LEFT_OUT = "forms.import.report.conditionLeftOut";
    /** {0} what the condition applies to */
    protected static final String MESSAGE_IMPORT_CONDITION_LEFT_OUT_UNDESCRIBED = "forms.import.report.conditionLeftOutUndescribed";
    /** {0} the title of the question */
    protected static final String MESSAGE_IMPORT_CONTROL_NOT_VALID = "forms.import.report.controlNotValid";
    /** {0} the title of the question, {1} how many of its answers lost their link */
    protected static final String MESSAGE_IMPORT_REFERENCE_LIST_LOST = "forms.import.report.referenceListLost";
    /** {0} the title of the question */
    protected static final String MESSAGE_IMPORT_FILE_LOST = "forms.import.report.fileLost";
    private static final String MESSAGE_TARGET_QUESTION = "forms.import.report.target.question";
    private static final String MESSAGE_TARGET_GROUP = "forms.import.report.target.group";
    private static final String MESSAGE_TARGET_TRANSITION = "forms.import.report.target.transition";
    private static final String MESSAGE_OPERATOR_PREFIX = "forms.import.report.operator.";

    protected final IFormDatabaseService _formDatabaseService;
    protected ObjectMapper _objectMapper;

    /**
     * Constructor required by CDI: Weld checks that every type of a normal-scoped bean is proxyable when it re-creates the client proxy of a
     * session read on another cluster member (the forms back office bean keeps this service), otherwise WELD-001435 and the bean of the user is
     * lost. Only used by the proxy, which delegates to the contextual instance.
     */
    protected AbstractFormJsonService( )
    {
        this( null );
    }

    protected AbstractFormJsonService( IFormDatabaseService formDatabaseService )
    {
        _formDatabaseService = formDatabaseService;
        SimpleModule timestampModule = new SimpleModule( "TimestampModule" );
        timestampModule.addSerializer( Timestamp.class, new TimestampSerializer( ) );
        timestampModule.addDeserializer( Timestamp.class, new TimestampDeserializer( ) );

        SimpleModule mapProviderModule = new SimpleModule( "MapProviderModule" );
        mapProviderModule.addSerializer( IMapProvider.class, new MapProviderSerializer( ) );
        
        _objectMapper = new ObjectMapper( ).configure( DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false ).registerModule( timestampModule ).registerModule( mapProviderModule );
    }

    /**
     * Export the step as a Json Object.
     * 
     * @return
     * @throws JsonProcessingException
     */
    public String jsonExportStep( int idForm, int idStep ) throws JsonProcessingException
    {
        StepJsonData jsonData = jsonExportStepAsData( idForm, idStep );
        return _objectMapper.writeValueAsString( jsonData );
    }

    /**
     * Export the step as a StepJsonData Object.
     * 
     * @return
     * @throws JsonProcessingException
     */
    public StepJsonData jsonExportStepAsData( int idForm, int idStep ) throws JsonProcessingException
    {
        StepJsonData jsonData = new StepJsonData( );

        jsonData.setStep( _formDatabaseService.findStepByPrimaryKey( idStep ) );
        jsonData.setGroupList( _formDatabaseService.getGroupsListByIdStepList( Collections.singletonList( idStep ) ) );

        List<Control> controlList = new ArrayList<>( );
        List<Question> questionList = _formDatabaseService.getQuestionsListByStep( idStep );
        for ( Question question : questionList )
        {
            for ( Field field : question.getEntry( ).getFields( ) )
            {
                Integer idItem = _formDatabaseService.findIdReferenceItemByIdField( field.getIdField( ) );
                if ( idItem > 0 )
                {
                    field.setLinkedItem( ReferenceItemHome.findByPrimaryKey( idItem ) );
                }
            }
            controlList.addAll( _formDatabaseService.getControlByQuestion( question.getId( ) ) );
        }

        // Only the controls whose target is in the step: the validation controls of its questions and the conditional displays of its displays.
        // A condition of a display of another step or of a transition (not exported with the step) would be imported on that display or transition
        List<FormDisplay> formDisplayList = getAllFormDisplays( idForm, idStep ).stream( ).filter( fd -> fd.getStepId( ) == idStep )
                .collect( Collectors.toList( ) );
        Set<Integer> setIdQuestion = questionList.stream( ).map( Question::getId ).collect( Collectors.toSet( ) );
        Set<Integer> setIdDisplay = formDisplayList.stream( ).map( FormDisplay::getId ).collect( Collectors.toSet( ) );
        controlList.removeIf( control -> !isControlTargetInStep( control, setIdQuestion, setIdDisplay ) );
        // a condition of a display of the step may depend on questions of other steps only: it is exported too, so that a copy within the form keeps
        // it, and an import elsewhere reports it instead of losing it without a word
        Set<Integer> setIdControl = controlList.stream( ).map( Control::getId ).collect( Collectors.toSet( ) );
        for ( FormDisplay formDisplay : formDisplayList )
        {
            for ( Control control : _formDatabaseService.getConditionalControlsByTarget( formDisplay.getId( ) ) )
            {
                if ( setIdControl.add( control.getId( ) ) )
                {
                    controlList.add( control );
                }
            }
        }

        List<ControlMapping> controlMappingList = new ArrayList<>( );
        for ( Control control : controlList )
        {
            controlMappingList.addAll( _formDatabaseService.getControlMappingListByIdControl( control.getId( ) ) );
        }

        Set<Integer> listControlGroup = controlList.stream().map( Control::getIdControlGroup ).collect( Collectors.toSet() );
        List<ControlGroup> controlGroupList = ControlGroupHome.getControlGroupsListByIds( new ArrayList<>(listControlGroup) );

        jsonData.setQuestionList( questionList );
        jsonData.setControlList( controlList );
        jsonData.setControlGroupList( controlGroupList );
        jsonData.setControlMappingList( controlMappingList );

        jsonData.setFormDisplayList( formDisplayList );
        jsonData.setControlDescriptionList( describeControls( controlList ) );

        return jsonData;
    }

    /**
     * Describes controls with the titles and labels of this form, for an import that would have to leave them out
     *
     * @param controlList
     *            the exported controls
     * @return their descriptions
     */
    protected List<ControlDescription> describeControls( List<Control> controlList )
    {
        List<ControlDescription> listDescriptions = new ArrayList<>( );

        for ( Control control : controlList )
        {
            ControlDescription description = new ControlDescription( );
            description.setIdControl( control.getId( ) );
            description.setValidatorName( control.getValidatorName( ) );

            List<String> listTitles = new ArrayList<>( );
            String strValue = control.getValue( );

            for ( Integer nIdQuestion : control.getListIdQuestion( ) == null ? Collections.<Integer> emptySet( ) : control.getListIdQuestion( ) )
            {
                Question question = _formDatabaseService.findQuestionByPrimaryKey( nIdQuestion );

                if ( question != null )
                {
                    listTitles.add( question.getTitle( ) );
                    strValue = labelOfAnswer( question, strValue );
                }
            }

            description.setQuestionTitles( listTitles );
            description.setValue( strValue );

            if ( control.getIdControlGroup( ) > 0 )
            {
                ControlGroupHome.findByPrimaryKey( control.getIdControlGroup( ) ).map( ControlGroup::getLogicalOperator )
                        .ifPresent( operator -> description.setLogicalOperator( operator.getLabel( ) ) );
            }

            listDescriptions.add( description );
        }

        return listDescriptions;
    }

    /**
     * The title of the answer a control value designates, when the value is the identifier of an answer of the question
     *
     * @param question
     *            the question checked
     * @param strValue
     *            the value of the control
     * @return the title of the answer, or the value itself
     */
    private static String labelOfAnswer( Question question, String strValue )
    {
        if ( question.getEntry( ) == null || question.getEntry( ).getFields( ) == null || !NumberUtils.isDigits( strValue ) )
        {
            return strValue;
        }

        int nIdField = NumberUtils.toInt( strValue );

        return question.getEntry( ).getFields( ).stream( ).filter( field -> field.getIdField( ) == nIdField ).map( Field::getTitle ).findFirst( )
                .orElse( strValue );
    }

    /**
     * Reports the imported controls whose value cannot be used: they are carried over as they are, and refuse all the answers until they are corrected
     *
     * @param controlList
     *            the controls of the import
     * @param questionList
     *            the questions of the import
     * @param groupList
     *            the groups of the import
     * @param formDisplayList
     *            the displays of the import
     * @param report
     *            the report
     */
    protected void reportControlsNotValid( List<Control> controlList, List<Question> questionList, List<Group> groupList, List<FormDisplay> formDisplayList,
            ImportReport report )
    {
        for ( Control control : controlList )
        {
            IValidator validator = StringUtils.isEmpty( control.getValidatorName( ) ) ? null : _entryServiceManager.getValidator( control.getValidatorName( ) );

            if ( validator != null && !validator.isValidControlValue( control.getValue( ) ) )
            {
                report.add( MESSAGE_IMPORT_CONTROL_NOT_VALID, targetOf( control, questionList, groupList, formDisplayList, report.getLocale( ) ) );
            }
        }
    }

    /**
     * Reports the controls an import left out, with the condition as it was in the exported form
     *
     * @param listLeftOut
     *            the controls left out
     * @param listDescriptions
     *            the descriptions written by the export
     * @param questionList
     *            the questions of the data, for the title of what a condition applies to
     * @param groupList
     *            the groups of the data
     * @param formDisplayList
     *            the displays of the data
     * @param report
     *            the report
     */
    protected void reportControlsLeftOut( List<Control> listLeftOut, List<ControlDescription> listDescriptions, List<Question> questionList,
            List<Group> groupList, List<FormDisplay> formDisplayList, ImportReport report )
    {
        for ( Control control : listLeftOut )
        {
            String strTarget = targetOf( control, questionList, groupList, formDisplayList, report.getLocale( ) );
            ControlDescription description = listDescriptions.stream( ).filter( d -> d.getIdControl( ) == control.getId( ) ).findFirst( ).orElse( null );

            if ( description == null || description.getQuestionTitles( ).isEmpty( ) )
            {
                report.add( MESSAGE_IMPORT_CONDITION_LEFT_OUT_UNDESCRIBED, strTarget );
                continue;
            }

            report.add( MESSAGE_IMPORT_CONDITION_LEFT_OUT, strTarget, describe( description, report.getLocale( ) ) );
        }
    }

    /**
     * Writes a condition in the language of the administrator: the questions it checks, the rule and the value expected
     */
    private String describe( ControlDescription description, Locale locale )
    {
        StringBuilder sbCondition = new StringBuilder( );
        sbCondition.append( description.getQuestionTitles( ).stream( ).map( strTitle -> "\u00ab " + strTitle + " \u00bb" ).collect( Collectors.joining( ", " ) ) );

        IValidator validator = _entryServiceManager.getValidator( description.getValidatorName( ) );
        // the validator holds its name already localized: it is localized when the validator is built
        String strRule = validator != null ? validator.getValidatorDisplayName( ) : description.getValidatorName( );
        sbCondition.append( " : " ).append( StringUtils.defaultString( strRule ) );

        if ( StringUtils.isNotEmpty( description.getValue( ) ) )
        {
            sbCondition.append( " \u00ab " ).append( description.getValue( ) ).append( " \u00bb" );
        }

        if ( description.getLogicalOperator( ) != null )
        {
            sbCondition.append( " (" ).append( I18nService.getLocalizedString( MESSAGE_OPERATOR_PREFIX + description.getLogicalOperator( ), locale ) )
                    .append( ")" );
        }

        return sbCondition.toString( );
    }

    /**
     * What a control applies to, in words: the question or the group it shows, the question it validates, or a transition
     */
    private static String targetOf( Control control, List<Question> questionList, List<Group> groupList, List<FormDisplay> formDisplayList,
            Locale locale )
    {
        if ( ControlType.VALIDATION.getLabel( ).equals( control.getControlType( ) ) )
        {
            return titleOfQuestion( questionList, control.getIdControlTarget( ), locale );
        }

        if ( ControlType.CONDITIONAL.getLabel( ).equals( control.getControlType( ) ) )
        {
            FormDisplay display = formDisplayList.stream( ).filter( fd -> fd.getId( ) == control.getIdControlTarget( ) ).findFirst( ).orElse( null );

            if ( display != null && CompositeDisplayType.GROUP.getLabel( ).equals( display.getCompositeType( ) ) )
            {
                String strTitle = groupList.stream( ).filter( group -> group.getId( ) == display.getCompositeId( ) ).map( Group::getTitle ).findFirst( )
                        .orElse( "" );
                return I18nService.getLocalizedString( MESSAGE_TARGET_GROUP, new Object [ ] {
                        strTitle
                }, locale );
            }

            return titleOfQuestion( questionList, display != null ? display.getCompositeId( ) : -1, locale );
        }

        return I18nService.getLocalizedString( MESSAGE_TARGET_TRANSITION, locale );
    }

    private static String titleOfQuestion( List<Question> questionList, int nIdQuestion, Locale locale )
    {
        String strTitle = questionList.stream( ).filter( question -> question.getId( ) == nIdQuestion ).map( Question::getTitle ).findFirst( ).orElse( "" );

        return I18nService.getLocalizedString( MESSAGE_TARGET_QUESTION, new Object [ ] {
                strTitle
        }, locale );
    }

    /**
     * Tells whether the target of a control belongs to the exported step
     * 
     * @param control
     *            the control
     * @param setIdQuestion
     *            the ids of the questions of the step
     * @param setIdDisplay
     *            the ids of the displays of the step
     * @return true for a validation control of a question of the step or a conditional control of a display of the step
     */
    private static boolean isControlTargetInStep( Control control, Set<Integer> setIdQuestion, Set<Integer> setIdDisplay )
    {
        if ( ControlType.VALIDATION.getLabel( ).equals( control.getControlType( ) ) )
        {
            return setIdQuestion.contains( control.getIdControlTarget( ) );
        }
        if ( ControlType.CONDITIONAL.getLabel( ).equals( control.getControlType( ) ) )
        {
            return setIdDisplay.contains( control.getIdControlTarget( ) );
        }
        return false;
    }

    /**
     * Reads a step exported as JSON, without importing it
     * 
     * @param json
     *            the JSON of the step, as written by {@link #jsonExportStep(int, int)}
     * @return the step data
     * @throws JsonProcessingException
     *             if the JSON is not a valid step export
     */
    public StepJsonData readStepJson( String json ) throws JsonProcessingException
    {
        return _objectMapper.readValue( json, StepJsonData.class );
    }

    /**
     * Returns an independent copy of step data, so that importing it never changes the original (a step template kept by its provider, for instance)
     * 
     * @param stepData
     *            the step data
     * @return the copy
     * @throws JsonProcessingException
     *             if the step data cannot be serialized
     */
    public StepJsonData copyStepData( StepJsonData stepData ) throws JsonProcessingException
    {
        return readStepJson( _objectMapper.writeValueAsString( stepData ) );
    }

    /**
     * Import the step from a Json Object.
     * 
     * @return
     */
    @Transactional
    public void jsonImportStep( int idForm, String json, Locale locale ) throws JsonProcessingException
    {
        jsonImportStep( idForm, json, new ImportReport( locale ) );
    }

    /**
     * Import the step from a Json Object, reporting what could not be carried
     *
     * @param idForm
     *            the form imported into
     * @param json
     *            the JSON of the step
     * @param report
     *            what the import could not carry
     * @throws JsonProcessingException
     *             if the JSON is not a valid step export
     */
    @Transactional
    public void jsonImportStep( int idForm, String json, ImportReport report ) throws JsonProcessingException
    {
        StepJsonData jsonData = _objectMapper.readValue( json, StepJsonData.class );

        jsonImportStep( idForm, jsonData, report );
    }

    /**
     * Import the step from its JSON data.
     *
     * @throws FormJsonImportException
     *             if the JSON data lacks a key
     */
    @Transactional
    public void jsonImportStep( int idForm, StepJsonData jsonData, Locale locale )
    {
        jsonImportStep( idForm, jsonData, new ImportReport( locale ) );
    }

    /**
     * Import the step from its JSON data, reporting what could not be carried
     *
     * @param idForm
     *            the form imported into
     * @param jsonData
     *            the data of the step
     * @param report
     *            what the import could not carry
     * @throws FormJsonImportException
     *             if the JSON data lacks a key or is inconsistent
     */
    @Transactional
    public void jsonImportStep( int idForm, StepJsonData jsonData, ImportReport report )
    {
        Locale locale = report.getLocale( );
        List<String> listMissingKeys = jsonData.findMissingKeys( );
        if ( !listMissingKeys.isEmpty( ) )
        {
            throw new FormJsonImportException( "Forms : the JSON data of the step lacks the keys " + listMissingKeys );
        }

        Step step = jsonData.getStep( );
        List<Group> groupList = jsonData.getGroupList( );
        List<Question> questionList = jsonData.getQuestionList( );
        List<Control> controlList = jsonData.getControlList( );
        List<ControlMapping> controlMappingList = jsonData.getControlMappingList( );
        List<ControlGroup> controlGroupList = jsonData.getControlGroupList( );
        List<FormDisplay> formDisplayList = jsonData.getFormDisplayList( );

        // a condition may depend on a question of another step: copied within its form it keeps it, imported elsewhere it is left out and reported
        Set<Integer> setQuestionsOfForm = _formDatabaseService.getListQuestionByForm( idForm ).stream( ).map( Question::getId )
                .collect( Collectors.toSet( ) );
        List<Control> listLeftOut = JsonImportReferences.pruneControls( controlList, controlMappingList, controlGroupList, questionList,
                formDisplayList, Collections.emptyList( ), setQuestionsOfForm );
        // nothing is written if the data is inconsistent in itself
        JsonImportReferences.checkReferences( Collections.singletonList( step ), groupList, Collections.emptyList( ), questionList, formDisplayList,
                controlList, controlMappingList, controlGroupList, Collections.emptyList( ), setQuestionsOfForm );
        reportControlsLeftOut( listLeftOut, jsonData.getControlDescriptionList( ), questionList, groupList, formDisplayList, report );
        reportControlsNotValid( controlList, questionList, groupList, formDisplayList, report );

        Object [ ] tabSTepTitleCopy = {
                step.getTitle( ),
        };
        String strTitleCopyStep = I18nService.getLocalizedString( PROPERTY_COPY_STEP_TITLE, tabSTepTitleCopy, locale );

        if ( strTitleCopyStep != null )
        {
            step.setTitle( strTitleCopyStep );
        }
        if ( step.isInitial( ) && StepHome.getInitialStep( idForm ) != null )
        {
            step.setInitial( false );
        }

        importSteps( idForm, Collections.singletonList( step ), groupList, null, questionList, formDisplayList );
        // a step is copied or imported in its own form: the files of the questions of this form may be kept
        importQuestions( idForm, questionList, controlList, controlMappingList, formDisplayList, null, idForm, report );
        importGroups( groupList, formDisplayList );
        importFormDisplay( idForm, formDisplayList, controlList );
        importControls( controlList, controlMappingList, controlGroupList );
    }

    protected void importSteps( int newIdForm, List<Step> stepList, List<Group> groupList, List<Transition> transitionList, List<Question> questionList,
            List<FormDisplay> formDisplayList )
    {
        Map<Integer, Integer> mapIdSteps = new HashMap<>( );
        for ( Step step : stepList )
        {
            int oldStepId = step.getId( );
            step.setIdForm( newIdForm );

            _formDatabaseService.createStep( step );
            int newStepId = step.getId( );

            mapIdSteps.put( oldStepId, newStepId );
        }

        if ( CollectionUtils.isNotEmpty( transitionList ) )
        {
            updateTransitionWithNewStep( transitionList, mapIdSteps );
        }
        updateGroupWithNewStep( groupList, mapIdSteps );
        updateQuestionWithNewStep( questionList, mapIdSteps );
        updateFormDisplayWithNewStep( formDisplayList, mapIdSteps );
    }

    protected void importQuestions( int newIdForm, List<Question> questionList, List<Control> controlList, List<ControlMapping> controlMappingList,
            List<FormDisplay> formDisplayList, List<FormExportConfig> formExportConfigList )
    {
        importQuestions( newIdForm, questionList, controlList, controlMappingList, formDisplayList, formExportConfigList, FormsConstants.DEFAULT_ID_VALUE );
    }

    /**
     * Imports the questions
     *
     * @param newIdForm
     *            the id of the form the questions are imported in
     * @param questionList
     *            the questions
     * @param controlList
     *            the controls
     * @param controlMappingList
     *            the control mappings
     * @param formDisplayList
     *            the displays
     * @param formExportConfigList
     *            the export configurations, or null
     * @param nIdSourceForm
     *            the form whose files the imported questions may keep (the form copied), or DEFAULT_ID_VALUE for none
     */
    protected void importQuestions( int newIdForm, List<Question> questionList, List<Control> controlList, List<ControlMapping> controlMappingList,
            List<FormDisplay> formDisplayList, List<FormExportConfig> formExportConfigList, int nIdSourceForm )
    {
        importQuestions( newIdForm, questionList, controlList, controlMappingList, formDisplayList, formExportConfigList, nIdSourceForm, null );
    }

    /**
     * Imports the questions, reporting what could not be carried
     *
     * @param newIdForm
     *            the id of the form the questions are imported in
     * @param questionList
     *            the questions
     * @param controlList
     *            the controls
     * @param controlMappingList
     *            the control mappings
     * @param formDisplayList
     *            the displays
     * @param formExportConfigList
     *            the export configurations, or null
     * @param nIdSourceForm
     *            the form whose files the imported questions may keep (the form copied), or DEFAULT_ID_VALUE for none
     * @param report
     *            what the import could not carry, or null
     */
    protected void importQuestions( int newIdForm, List<Question> questionList, List<Control> controlList, List<ControlMapping> controlMappingList,
            List<FormDisplay> formDisplayList, List<FormExportConfig> formExportConfigList, int nIdSourceForm, ImportReport report )
    {

        Map<Integer, Integer> mapIdFields = new HashMap<>( );

        Map<Integer, Integer> mapIdQuestions = new HashMap<>( );
        Set<String> setQuestionCodes = _formDatabaseService.getListQuestionByForm( newIdForm ).stream( ).map( Question::getCode )
                .collect( Collectors.toSet( ) );
        for ( Question question : questionList )
        {
            int oldIdQuestion = question.getId( );

            Entry entry = question.getEntry( );
            // An export made before LUT-36410 carries no plugin on the entry type (the entry was read without it): the questions of a form use the entry
            // types of the forms
            if ( entry.getEntryType( ) != null && StringUtils.isBlank( entry.getEntryType( ).getPlugin( ) ) )
            {
                entry.getEntryType( ).setPlugin( FormsPlugin.PLUGIN_NAME );
            }
            // The ids of the derived entry types differ from one instance to the other
            entry.setEntryType( CDI.current( ).select( DerivedEntryTypeService.class ).get( ).resolveImportedEntryType( entry.getEntryType( ) ) );
            // only an entry type of the forms that exists here: the type of another plugin (or an unknown one) is refused, nothing is imported
            if ( !FormsEntryUtils.isFormsEntryType( entry.getEntryType( ) ) )
            {
                throw new FormJsonImportException( "Forms : the question " + question.getCode( ) + " uses an entry type that is not an entry type of the forms" );
            }
            entry.setIdResource( newIdForm );
            entry.setResourceType( Form.RESOURCE_TYPE );
            _formDatabaseService.createEntry( entry );
            question.setIdEntry( entry.getIdEntry( ) );
            synchronizeQuestionCode( question, entry, setQuestionCodes );

            List<Field> fieldList = entry.getFields( );
            int nLinkDropped = 0;
            for ( Field field : fieldList )
            {
                int oldIdField = field.getIdField();

                if ( !isImportableFileKey( field, nIdSourceForm ) )
                {
                    LOGGER.warn( "Forms JSON import: the file of the question {} is not imported (not a file of the form copied)", question.getCode( ) );
                    if ( report != null && StringUtils.isNotEmpty( field.getValue( ) ) )
                    {
                        report.add( MESSAGE_IMPORT_FILE_LOST, question.getTitle( ) );
                    }
                    continue;
                }

                // the link travels as the identifier the item had where the form was exported: elsewhere that number designates another item, or none
                if ( field.getLinkedItem( ) != null && !isLinkedItemOfThisInstance( field.getLinkedItem( ) ) )
                {
                    field.setLinkedItem( null );
                    nLinkDropped++;
                }

                field.setParentEntry( entry );
                _formDatabaseService.createField( field );
                mapIdFields.put( oldIdField, field.getIdField() );
            }

            if ( nLinkDropped > 0 && report != null )
            {
                report.add( MESSAGE_IMPORT_REFERENCE_LIST_LOST, question.getTitle( ), nLinkDropped );
            }

            _formDatabaseService.createQuestion( question );

            int newIdQuestion = question.getId( );

            mapIdQuestions.put( oldIdQuestion, newIdQuestion );
        }
        updateControlWithNewQuestion( controlMappingList, controlList, mapIdQuestions, mapIdFields );
        updateFormDisplayWithNewQuestion( formDisplayList, mapIdQuestions );
        if ( CollectionUtils.isNotEmpty( formExportConfigList ) )
        {
            updateExportConfigWithNewQuestion( formExportConfigList, mapIdQuestions );
        }
    }

    /**
     * Check if the question has a unique code, if not, generate an available one.
     *
     * @param question the imported question
     * @param entry the imported question entry
     * @param setQuestionCodes the codes already used in the target form
     */
    /**
     * Whether a reference item carried by an imported form is the one this instance holds under that identifier: same identifier, code and name.
     * Importing into the instance the form came from, which is what a copy does, finds the very item exported.
     *
     * @param itemExported
     *            the item as the exported form carries it
     * @return true when this instance holds that same item
     */
    private static boolean isLinkedItemOfThisInstance( ReferenceItem itemExported )
    {
        ReferenceItem itemHere = ReferenceItemHome.findByPrimaryKey( itemExported.getId( ) );

        return itemHere != null && StringUtils.equals( itemHere.getCode( ), itemExported.getCode( ) )
                && StringUtils.equals( itemHere.getName( ), itemExported.getName( ) );
    }

    /**
     * Tells whether a field of an imported question may be created: the downloadable file of a question is a key of the file store, kept only if
     * a question of the form copied already holds it (copy of a step or a form); a key coming from a file would designate any file of the store
     *
     * @param field
     *            the field
     * @param nIdSourceForm
     *            the form copied, or DEFAULT_ID_VALUE
     * @return true if the field may be created
     */
    static boolean isImportableFileKey( Field field, int nIdSourceForm )
    {
        // whatever the case of the code: the database may compare it without case
        if ( !IEntryTypeService.FIELD_DOWNLOADABLE_FILE.equalsIgnoreCase( StringUtils.trimToEmpty( field.getCode( ) ) ) )
        {
            return true;
        }

        return nIdSourceForm != FormsConstants.DEFAULT_ID_VALUE && field.getValue( ) != null
                && FieldHome.existsByCodeAndValueInResource( IEntryTypeService.FIELD_DOWNLOADABLE_FILE, field.getValue( ), nIdSourceForm, Form.RESOURCE_TYPE );
    }

    private void synchronizeQuestionCode( Question question, Entry entry, Set<String> setQuestionCodes )
    {
        String strCode = entry.getCode( );
        if ( StringUtils.isEmpty( strCode ) || !setQuestionCodes.add( strCode ) )
        {
            strCode = generateAvailableQuestionCode( entry.getIdEntry( ), setQuestionCodes );
            entry.setCode( strCode );
            _formDatabaseService.updateEntry( entry );
        }

        question.setCode( strCode );
    }

    /**
     * Generates a technical code that is available in the target form.
     *
     * @param nIdEntry the imported entry identifier
     * @param setQuestionCodes the codes already used in the target form
     * @return an available question code
     */
    private String generateAvailableQuestionCode( int nIdEntry, Set<String> setQuestionCodes )
    {
        return FormsEntryUtils.generateAvailableQuestionCode( nIdEntry, setQuestionCodes );
    }

    protected void importGroups( List<Group> groupList, List<FormDisplay> formDisplayList )
    {
        Map<Integer, Integer> mapIdGroups = new HashMap<>( );
        for ( Group group : groupList )
        {
            int oldId = group.getId( );

            _formDatabaseService.createGroup( group );

            int newId = group.getId( );

            mapIdGroups.put( oldId, newId );
        }
        updateFormDisplayWithNewGroup( formDisplayList, mapIdGroups );
    }

    protected void importFormDisplay( int newIdForm, List<FormDisplay> formDisplayList, List<Control> controlList )
    {
        Map<Integer, Integer> mapIdFormDisplay = new HashMap<>( );
        for ( FormDisplay formDisplay : formDisplayList )
        {
            int oldId = formDisplay.getId( );
            formDisplay.setFormId( newIdForm );
            _formDatabaseService.createFormDisplay( formDisplay );

            int newId = formDisplay.getId( );

            mapIdFormDisplay.put( oldId, newId );
        }
        for ( FormDisplay formDisplay : formDisplayList )
        {
            if ( formDisplay.getParentId( ) > 0 )
            {
                formDisplay.setParentId( mapIdFormDisplay.get( formDisplay.getParentId( ) ) );
            }
            // Update id parent and display order
            _formDatabaseService.updateFormDisplay( formDisplay );
        }
        updateControlWithFormDisplay( controlList, mapIdFormDisplay );
    }

    protected void importControls( List<Control> controlList, List<ControlMapping> controlMappingList, List<ControlGroup> controlGroupList )
    {

        Map<Integer, Integer> mapIdControlGroup = new HashMap<>( );
        for (ControlGroup controlGroup : controlGroupList)
        {
            int oldId = controlGroup.getId( );
            _formDatabaseService.createControlGroup( controlGroup );
            int newId = controlGroup.getId( );

            mapIdControlGroup.put( oldId, newId );
        }

        Map<Integer, Integer> mapIdControls = new HashMap<>( );
        for ( Control control : controlList )
        {
            if ( mapIdControlGroup.containsKey( control.getIdControlGroup() ) )
            {
                control.setIdControlGroup( mapIdControlGroup.get( control.getIdControlGroup() ) );
            }

            int oldId = control.getId( );
            _formDatabaseService.createControl( control );
            int newId = control.getId( );

            mapIdControls.put( oldId, newId );
        }

        for ( ControlMapping controlMapping : controlMappingList )
        {
            _formDatabaseService.createMappingControl( mapIdControls.get( controlMapping.getIdControl( ) ), controlMapping.getIdQuestion( ),
                    controlMapping.getValue( ) );
        }
    }

    private void updateGroupWithNewStep( List<Group> groupList, Map<Integer, Integer> mapIdSteps )
    {
        for ( Group group : groupList )
        {
            group.setIdStep( mapIdSteps.get( group.getIdStep( ) ) );
        }
    }

    private void updateQuestionWithNewStep( List<Question> questionList, Map<Integer, Integer> mapIdSteps )
    {
        for ( Question question : questionList )
        {
            question.setIdStep( mapIdSteps.get( question.getIdStep( ) ) );
        }
    }

    private void updateFormDisplayWithNewStep( List<FormDisplay> formDisplayList, Map<Integer, Integer> mapIdSteps )
    {
        for ( FormDisplay formDisplay : formDisplayList )
        {
            formDisplay.setStepId( mapIdSteps.get( formDisplay.getStepId( ) ) );
        }
    }

    private void updateExportConfigWithNewQuestion( List<FormExportConfig> formExportConfigList, Map<Integer, Integer> mapIdQuestions )
    {
        for ( FormExportConfig config : formExportConfigList )
        {
            int idQuestion = NumberUtils.toInt( config.getField( ), -1 );
            if ( idQuestion != -1 )
            {
                config.setField( String.valueOf( mapIdQuestions.get( idQuestion ) ) );
            }
        }
    }

    private void updateControlWithNewQuestion( List<ControlMapping> controlMappingList, List<Control> controlList, Map<Integer, Integer> mapIdQuestions,
                                               Map<Integer, Integer> mapIdFields)
    {
        for ( Control control : controlList )
        {
            Set<Integer> newSetId = new HashSet<>( );
            Set<Integer> oldSetId = control.getListIdQuestion( );

            for ( Integer oldId : oldSetId )
            {
                // a question that is not imported is a question of the form imported into, which a condition copied within its form keeps
                newSetId.add( mapIdQuestions.getOrDefault( oldId, oldId ) );
            }
            control.setListIdQuestion( newSetId );

            if ( ControlType.VALIDATION.getLabel( ).equals( control.getControlType( ) ) )
            {
                control.setIdControlTarget( mapIdQuestions.get( control.getIdControlTarget( ) ) );
            }

            if ( StringUtils.isNotEmpty( control.getValidatorName( ) ) ) {
                IValidator validator = _entryServiceManager.getValidator( control.getValidatorName() );
                if ( validator != null )
                {
                    control.setValue( validator.getNewValidatorValue( control, mapIdFields ) );
                }
            }

        }
        for ( ControlMapping controlMapping : controlMappingList )
        {
            controlMapping.setIdQuestion( mapIdQuestions.getOrDefault( controlMapping.getIdQuestion( ), controlMapping.getIdQuestion( ) ) );
        }
    }

    private void updateFormDisplayWithNewQuestion( List<FormDisplay> formDisplayList, Map<Integer, Integer> mapIdQuestions )
    {
        for ( FormDisplay formDisplay : formDisplayList )
        {
            if ( CompositeDisplayType.QUESTION.getLabel( ).equals( formDisplay.getCompositeType( ) ) )
            {
                formDisplay.setCompositeId( mapIdQuestions.get( formDisplay.getCompositeId( ) ) );
            }
        }
    }

    private void updateFormDisplayWithNewGroup( List<FormDisplay> formDisplayList, Map<Integer, Integer> mapIdGroup )
    {
        for ( FormDisplay formDisplay : formDisplayList )
        {
            if ( CompositeDisplayType.GROUP.getLabel( ).equals( formDisplay.getCompositeType( ) ) )
            {
                formDisplay.setCompositeId( mapIdGroup.get( formDisplay.getCompositeId( ) ) );
            }
        }
    }

    private void updateControlWithFormDisplay( List<Control> controlList, Map<Integer, Integer> mapIdFormDisplay )
    {
        for ( Control control : controlList )
        {
            if ( ControlType.CONDITIONAL.getLabel( ).equals( control.getControlType( ) ) && mapIdFormDisplay.containsKey( control.getIdControlTarget( ) ) )
            {
                control.setIdControlTarget( mapIdFormDisplay.get( control.getIdControlTarget( ) ) );
            }
        }
    }

    private void updateTransitionWithNewStep( List<Transition> transitionList, Map<Integer, Integer> mapIdSteps )
    {
        for ( Transition transition : transitionList )
        {
            transition.setFromStep( mapIdSteps.get( transition.getFromStep( ) ) );
            transition.setNextStep( mapIdSteps.get( transition.getNextStep( ) ) );
        }
    }

    protected abstract List<FormDisplay> getAllFormDisplays( int idForm, int idStep );
}
