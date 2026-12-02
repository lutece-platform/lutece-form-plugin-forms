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
import fr.paris.lutece.portal.service.util.AppLogService;
import fr.paris.lutece.plugins.genericattributes.service.entrytype.IEntryTypeService;
import fr.paris.lutece.plugins.genericattributes.business.FieldHome;
import fr.paris.lutece.plugins.forms.business.ControlGroup;
import fr.paris.lutece.plugins.forms.business.ControlGroupHome;
import fr.paris.lutece.plugins.forms.service.EntryServiceManager;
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
import fr.paris.lutece.plugins.referencelist.business.ReferenceItemHome;
import fr.paris.lutece.portal.service.i18n.I18nService;
import jakarta.enterprise.inject.spi.CDI;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;

public abstract class AbstractFormJsonService
{
    @Inject
    private EntryServiceManager _entryServiceManager;

    private static final String PROPERTY_COPY_STEP_TITLE = "forms.copyStep.title";
    private static final String QUESTION_CODE_PREFIX = "question_";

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

        return jsonData;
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
        StepJsonData jsonData = _objectMapper.readValue( json, StepJsonData.class );

        jsonImportStep( idForm, jsonData, locale );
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
        List<String> listMissingKeys = jsonData.findMissingKeys( );
        if ( !listMissingKeys.isEmpty( ) )
        {
            throw new FormJsonImportException( "Forms : the JSON data of the step lacks the keys " + listMissingKeys );
        }
        // nothing is written if the file refers to an object of another form
        JsonImportReferences.checkStep( jsonData );

        Step step = jsonData.getStep( );
        List<Group> groupList = jsonData.getGroupList( );
        List<Question> questionList = jsonData.getQuestionList( );
        List<Control> controlList = jsonData.getControlList( );
        List<ControlMapping> controlMappingList = jsonData.getControlMappingList( );
        List<ControlGroup> controlGroupList = jsonData.getControlGroupList( );
        List<FormDisplay> formDisplayList = jsonData.getFormDisplayList( );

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
        importQuestions( idForm, questionList, controlList, controlMappingList, formDisplayList, null, idForm );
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

        Map<Integer, Integer> mapIdFields = new HashMap<>( );

        Map<Integer, Integer> mapIdQuestions = new HashMap<>( );
        Set<String> setQuestionCodes = _formDatabaseService.getListQuestionByForm( newIdForm ).stream( ).map( Question::getCode )
                .collect( Collectors.toSet( ) );
        for ( Question question : questionList )
        {
            int oldIdQuestion = question.getId( );

            Entry entry = question.getEntry( );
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
            for ( Field field : fieldList )
            {
                int oldIdField = field.getIdField();

                if ( !isImportableFileKey( field, nIdSourceForm ) )
                {
                    AppLogService.info( "Forms JSON import: the file of the question {} is not imported (not a file of the form copied)", question.getCode( ) );
                    continue;
                }

                field.setParentEntry( entry );
                _formDatabaseService.createField( field );
                mapIdFields.put( oldIdField, field.getIdField() );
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
        String strBaseCode = QUESTION_CODE_PREFIX + nIdEntry;
        String strCode = strBaseCode;
        int nSuffix = 1;

        while ( !setQuestionCodes.add( strCode ) )
        {
            strCode = strBaseCode + "_" + nSuffix++;
        }
        return strCode;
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
                newSetId.add( mapIdQuestions.get( oldId ) );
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
            controlMapping.setIdQuestion( mapIdQuestions.get( controlMapping.getIdQuestion( ) ) );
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
