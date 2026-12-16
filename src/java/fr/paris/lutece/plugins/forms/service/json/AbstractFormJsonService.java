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
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

import fr.paris.lutece.plugins.forms.business.ControlGroup;
import fr.paris.lutece.plugins.forms.business.ControlGroupHome;
import fr.paris.lutece.plugins.forms.service.EntryServiceManager;
import fr.paris.lutece.plugins.forms.validation.IValidator;
import fr.paris.lutece.plugins.forms.validation.ICustomImportableControl;
import org.apache.commons.collections.CollectionUtils;
import org.apache.commons.text.StringEscapeUtils;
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
import fr.paris.lutece.plugins.forms.business.Transition;
import fr.paris.lutece.plugins.forms.business.export.FormExportConfig;
import fr.paris.lutece.plugins.forms.service.FormsPlugin;
import fr.paris.lutece.plugins.forms.service.cache.FormsCacheService;
import fr.paris.lutece.plugins.forms.service.IFormDatabaseService;
import fr.paris.lutece.plugins.genericattributes.business.Entry;
import fr.paris.lutece.plugins.genericattributes.business.Field;
import fr.paris.lutece.plugins.genericattributes.service.entrytype.IEntryTypeService;
import fr.paris.lutece.plugins.forms.util.FormsEntryUtils;
import fr.paris.lutece.plugins.referencelist.business.ReferenceHome;
import fr.paris.lutece.plugins.referencelist.business.ReferenceItem;
import fr.paris.lutece.plugins.referencelist.business.ReferenceItemHome;
import fr.paris.lutece.portal.service.i18n.I18nService;
import fr.paris.lutece.portal.service.spring.SpringContextService;
import fr.paris.lutece.portal.service.util.AppException;
import fr.paris.lutece.portal.service.util.AppLogService;
import fr.paris.lutece.util.sql.TransactionManager;

public abstract class AbstractFormJsonService
{
    /** {0} the title of the question, {1} how many of its answers lost their link */
    protected static final String MESSAGE_IMPORT_REFERENCE_LIST_LOST = "forms.import.report.referenceListLost";
    protected static final String MESSAGE_IMPORT_REFERENCE_LIST_UNBOUND = "forms.import.report.referenceListUnbound";
    /** {0} the number of conditions and controls left out */
    protected static final String MESSAGE_IMPORT_CONTROLS_LOST = "forms.import.report.controlsLost";
    /** {0} the number of conditions and controls that lost some of their questions */
    protected static final String MESSAGE_IMPORT_CONTROLS_NARROWED = "forms.import.report.controlsNarrowed";

    private static final String PROPERTY_COPY_STEP_TITLE = "forms.copyStep.title";
    private static final String QUESTION_CODE_PREFIX = "question_";
    /** {0} the title of the question whose file was not carried over */
    protected static final String MESSAGE_IMPORT_FILE_LOST = "forms.import.report.fileLost";

    protected final IFormDatabaseService _formDatabaseService;
    protected ObjectMapper _objectMapper;

    protected AbstractFormJsonService( IFormDatabaseService formDatabaseService )
    {
        _formDatabaseService = formDatabaseService;
        SimpleModule timestampModule = new SimpleModule( "TimestampModule" );
        timestampModule.addSerializer( Timestamp.class, new TimestampSerializer( ) );
        timestampModule.addDeserializer( Timestamp.class, new TimestampDeserializer( ) );

        _objectMapper = new ObjectMapper( ).configure( DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false ).registerModule( timestampModule );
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
            addControlsOnce( controlList, _formDatabaseService.getControlByQuestion( question.getId( ) ) );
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

        List<FormDisplay> formDisplayList = getAllFormDisplays( idForm, idStep );
        jsonData.setFormDisplayList( formDisplayList.stream( ).filter( fd -> fd.getStepId( ) == idStep ).collect( Collectors.toList( ) ) );

        // the controls are gathered from the questions they depend on : a condition showing a display of this step that depends on questions of
        // other steps only is not among them, and the import says so rather than giving an unconditional display without a word
        Set<Integer> setIdControl = controlList.stream( ).map( Control::getId ).collect( Collectors.toSet( ) );
        jsonData.setControlsLeftOut( (int) jsonData.getFormDisplayList( ).stream( )
                .flatMap( fd -> _formDatabaseService.getConditionalControlsByTarget( fd.getId( ) ).stream( ) )
                .filter( control -> setIdControl.add( control.getId( ) ) ).count( ) );

        return jsonData;
    }

    /**
     * Import the step from a Json Object.
     * 
     * @return
     */
    public List<String> jsonImportStep( int idForm, String json, Locale locale ) throws JsonProcessingException
    {
        StepJsonData jsonData = _objectMapper.readValue( json, StepJsonData.class );

        return jsonImportStep( idForm, jsonData, locale );
    }

    public List<String> jsonImportStep( int idForm, StepJsonData jsonData, Locale locale )
    {
        // what the import cannot carry, gathered as it runs and shown to whoever asked for it
        List<String> listReport = new ArrayList<>( );
        Step step = jsonData.getStep( );
        List<Group> groupList = jsonData.getGroupList( );
        List<Question> questionList = jsonData.getQuestionList( );
        List<Control> controlList = jsonData.getControlList( );
        List<ControlMapping> controlMappingList = jsonData.getControlMappingList( );
        List<ControlGroup> controlGroupList = jsonData.getControlGroupList( );
        List<FormDisplay> formDisplayList = jsonData.getFormDisplayList( );

        // every control the import does not create is reported : those the export already left out, and those dropped on the way
        int nControls = controlList.size( ) + jsonData.getControlsLeftOut( );

        dropTransitionControls( controlList );

        Object [ ] tabSTepTitleCopy = {
                step.getTitle( ),
        };
        String strTitleCopyStep = I18nService.getLocalizedString( PROPERTY_COPY_STEP_TITLE, tabSTepTitleCopy, locale );

        if ( strTitleCopyStep != null )
        {
            step.setTitle( strTitleCopyStep );
        }

        TransactionManager.beginTransaction( FormsPlugin.getPlugin( ) );

        try
        {
            importSteps( idForm, Collections.singletonList( step ), groupList, null, questionList, formDisplayList );
            importQuestions( idForm, questionList, controlList, controlMappingList, formDisplayList, null, locale, listReport );
            importGroups( groupList, formDisplayList );
            importFormDisplay( idForm, formDisplayList, controlList );
            importControls( controlList, controlMappingList, controlGroupList );
            reportControlsLost( nControls - controlList.size( ), locale, listReport );

            TransactionManager.commitTransaction( FormsPlugin.getPlugin( ) );

            return listReport;
        }
        catch( Exception e )
        {
            TransactionManager.rollBack( FormsPlugin.getPlugin( ) );
            // the caches were repopulated while the transaction was running : they now describe rows the rollback has undone
            SpringContextService.<FormsCacheService> getBean( FormsCacheService.BEAN_NAME ).resetCache( );
            throw new AppException( "Forms : the import of a step into the form " + idForm + " failed", e );
        }
    }

    /**
     * Drops the transition controls of an imported step.
     * 
     * A transition control targets a transition, and a step payload carries none : keeping it would create a brand new condition on the transition of the
     * SOURCE form, which the import is not supposed to touch, or point at a transition belonging to another form.
     * 
     * @param controlList
     *            the imported controls
     */
    /**
     * Adds controls to the export, skipping those already collected.
     * 
     * A control attached to several questions is returned once per question : exporting it twice makes the import create it twice, and the mappings of both
     * copies end up on the second row only.
     * 
     * @param controlList
     *            the controls collected so far
     * @param listToAdd
     *            the controls of one more question
     */
    protected static void addControlsOnce( List<Control> controlList, List<Control> listToAdd )
    {
        for ( Control control : listToAdd )
        {
            if ( controlList.stream( ).noneMatch( collected -> collected.getId( ) == control.getId( ) ) )
            {
                controlList.add( control );
            }
        }
    }

    private void dropTransitionControls( List<Control> controlList )
    {
        for ( Control control : controlList )
        {
            if ( ControlType.TRANSITION.getLabel( ).equals( control.getControlType( ) ) )
            {
                AppLogService.error( "Forms import : control {} targets a transition, which a step import cannot remap, it is ignored", control.getId( ) );
            }
        }

        controlList.removeIf( control -> ControlType.TRANSITION.getLabel( ).equals( control.getControlType( ) ) );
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

    /**
     * Notes, in the administrator's language, one thing the import could not carry.
     *
     * @param listReport
     *            what the import gathers as it runs, shown once it is over
     * @param strKey
     *            the message key
     * @param locale
     *            the administrator's locale
     * @param args
     *            what the message names
     */
    protected void report( List<String> listReport, String strKey, Locale locale, Object... args )
    {
        // the arguments come from the imported file, and the message is displayed as HTML
        Object [ ] tabEscapedArgs = new Object [ args.length];

        for ( int nIndex = 0; nIndex < args.length; nIndex++ )
        {
            tabEscapedArgs [nIndex] = ( args [nIndex] instanceof String ) ? StringEscapeUtils.escapeHtml4( (String) args [nIndex] ) : args [nIndex];
        }

        listReport.add( I18nService.getLocalizedString( strKey, tabEscapedArgs, locale ) );
    }

    /**
     * Notes the conditions and controls the import left out, whose questions or display are not part of it.
     *
     * @param nControlsLost
     *            the number of controls left out
     * @param locale
     *            the administrator's locale
     * @param listReport
     *            what the import gathers as it runs
     */
    protected void reportControlsLost( int nControlsLost, Locale locale, List<String> listReport )
    {
        if ( nControlsLost > 0 )
        {
            report( listReport, MESSAGE_IMPORT_CONTROLS_LOST, locale, nControlsLost );
        }
    }

    protected void importQuestions( int newIdForm, List<Question> questionList, List<Control> controlList, List<ControlMapping> controlMappingList,
            List<FormDisplay> formDisplayList, List<FormExportConfig> formExportConfigList, Locale locale, List<String> listReport )
    {

        Map<Integer, Integer> mapIdFields = new HashMap<>( );

        Map<Integer, Integer> mapIdQuestions = new HashMap<>( );
        Set<String> setQuestionCodes = _formDatabaseService.getListQuestionByForm( newIdForm ).stream( ).map( Question::getCode )
                .collect( Collectors.toSet( ) );
        for ( Question question : questionList )
        {
            int oldIdQuestion = question.getId( );

            Entry entry = question.getEntry( );
            entry.setIdResource( newIdForm );
            entry.setResourceType( Form.RESOURCE_TYPE );
            _formDatabaseService.createEntry( entry );
            question.setIdEntry( entry.getIdEntry( ) );
            synchronizeQuestionCode( question, entry, setQuestionCodes );

            List<Field> fieldList = entry.getFields( );
            int nLinkDropped = 0;
            boolean bUnbound = unbindForeignReferenceList( fieldList );

            for ( Field field : fieldList )
            {
                int oldIdField = field.getIdField();

                field.setParentEntry( entry );

                if ( field.getLinkedItem( ) != null && !isLinkedItemOfThisInstance( field.getLinkedItem( ) ) )
                {
                    field.setLinkedItem( null );
                    nLinkDropped++;
                }

                if ( IEntryTypeService.FIELD_DOWNLOADABLE_FILE.equals( field.getCode( ) ) )
                {
                    // the imported field holds the key of the file it was exported with : the copy gets a file of its own, and a key designating
                    // no such file here is not kept
                    String strKeyCopy = FormsEntryUtils.copyDownloadableFile( field, true );

                    if ( strKeyCopy == null )
                    {
                        report( listReport, MESSAGE_IMPORT_FILE_LOST, locale, question.getTitle( ) );

                        continue;
                    }

                    field.setValue( strKeyCopy );
                }

                _formDatabaseService.createField( field );
                mapIdFields.put( oldIdField, field.getIdField() );
            }

            if ( bUnbound )
            {
                // the line on the binding says it all : the answers keep their text, and the list has to be bound again for them to follow it
                AppLogService.error( "Forms import : the question {} was bound to a reference list this instance does not hold, the binding is removed",
                        question.getCode( ) );
                report( listReport, MESSAGE_IMPORT_REFERENCE_LIST_UNBOUND, locale, question.getTitle( ) );
            }
            else
                if ( nLinkDropped > 0 )
                {
                    // one line for the question, not one per answer : a list of twenty choices would otherwise bury what it says
                    AppLogService.error( "Forms import : the question {} loses the link of {} of its answers to a reference list, this instance holds "
                            + "no such items. The list has to be bound again for them.", question.getCode( ), nLinkDropped );
                    report( listReport, MESSAGE_IMPORT_REFERENCE_LIST_LOST, locale, question.getTitle( ), nLinkDropped );
                }

            _formDatabaseService.createQuestion( question );

            int newIdQuestion = question.getId( );

            mapIdQuestions.put( oldIdQuestion, newIdQuestion );
        }
        int nControlsNarrowed = updateControlWithNewQuestion( controlMappingList, controlList, mapIdQuestions, mapIdFields );

        if ( nControlsNarrowed > 0 )
        {
            report( listReport, MESSAGE_IMPORT_CONTROLS_NARROWED, locale, nControlsNarrowed );
        }
        updateFormDisplayWithNewQuestion( formDisplayList, mapIdQuestions );
        if ( CollectionUtils.isNotEmpty( formExportConfigList ) )
        {
            updateExportConfigWithNewQuestion( formExportConfigList, mapIdQuestions );
        }
    }


    /**
     * Removes the binding of an imported question to a reference list this instance does not hold.
     *
     * The binding travels as the identifier the list had where the form was exported from, in the title of the field coded use_ref_list. Kept as
     * it was, it designated no list here, the question showing a bound list whose choices never change, or another list under the same number,
     * whose new items were then pushed into the question. It is kept when the list exists here and the items its answers are linked to are its
     * own, which duplicating a form within its instance always finds.
     *
     * @param fieldList
     *            the fields of the imported question, before they are created
     * @return true when a binding was removed
     */
    private boolean unbindForeignReferenceList( List<Field> fieldList )
    {
        Field fieldRefList = fieldList.stream( ).filter( field -> IEntryTypeService.FIELD_USE_REF_LIST.equals( field.getCode( ) ) ).findFirst( )
                .orElse( null );
        int nIdList = ( fieldRefList == null ) ? -1 : NumberUtils.toInt( fieldRefList.getTitle( ), -1 );

        if ( nIdList <= 0 )
        {
            return false;
        }

        boolean bListOfThisInstance = ReferenceHome.findByPrimaryKey( nIdList ) != null && fieldList.stream( ).map( Field::getLinkedItem )
                .filter( Objects::nonNull ).allMatch( item -> isLinkedItemOfThisInstance( item ) && item.getIdreference( ) == nIdList );

        if ( bListOfThisInstance )
        {
            return false;
        }

        fieldRefList.setTitle( String.valueOf( -1 ) );
        fieldRefList.setValue( String.valueOf( false ) );

        return true;
    }

    /**
     * Whether a reference item carried by an imported form is the one this instance holds under that identifier.
     *
     * The link travels as the identifier the item had where the form was exported from, and nothing in genatt_referenceitem_field refuses an
     * identifier designating nothing : importing a form into another instance used to bind its choices to whichever items happened to carry those
     * numbers there, or to none, and the question then offered answers nobody chose, with nothing said. Importing a form into the instance it came
     * from, which is what duplicating one does, finds the very item it exported, so the link is kept.
     *
     * @param itemExported
     *            the item as the exported form carries it
     * @return true when this instance holds that same item
     */
    private boolean isLinkedItemOfThisInstance( ReferenceItem itemExported )
    {
        ReferenceItem itemHere = ReferenceItemHome.findByPrimaryKey( itemExported.getId( ) );

        return itemHere != null && StringUtils.equals( itemHere.getCode( ), itemExported.getCode( ) )
                && StringUtils.equals( itemHere.getName( ), itemExported.getName( ) );
    }

    /**
     * Check if the question has a unique code, if not, generate an available one.
     *
     * @param question the imported question
     * @param entry the imported question entry
     * @param setQuestionCodes the codes already used in the target form
     */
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
                // The display is already created : a missing parent moves it to the root of its step,
                // rather than leaving it pointing at a display of the source form
                if ( isUnresolvedReference( mapIdFormDisplay, formDisplay.getParentId( ), "display " + formDisplay.getId( ), "parent display" ) )
                {
                    formDisplay.setParentId( 0 );
                }
                else
                {
                    formDisplay.setParentId( mapIdFormDisplay.get( formDisplay.getParentId( ) ) );
                }
            }
            // Update id parent and display order
            _formDatabaseService.updateFormDisplay( formDisplay );
        }
        updateControlWithFormDisplay( controlList, mapIdFormDisplay );
    }

    protected void importControls( List<Control> controlList, List<ControlMapping> controlMappingList, List<ControlGroup> controlGroupList )
    {

        // a group whose every control has been dropped would never be referenced nor reclaimed
        Set<Integer> setReferencedGroup = controlList.stream( ).map( Control::getIdControlGroup ).collect( Collectors.toSet( ) );

        Map<Integer, Integer> mapIdControlGroup = new HashMap<>( );
        for (ControlGroup controlGroup : controlGroupList)
        {
            if ( !setReferencedGroup.contains( controlGroup.getId( ) ) )
            {
                continue;
            }

            int oldId = controlGroup.getId( );
            _formDatabaseService.createControlGroup( controlGroup );
            int newId = controlGroup.getId( );

            mapIdControlGroup.put( oldId, newId );
        }

        Map<Integer, Integer> mapIdControls = new HashMap<>( );
        for ( Control control : controlList )
        {
            if ( control.getIdControlGroup( ) > 0 && !mapIdControlGroup.containsKey( control.getIdControlGroup( ) ) )
            {
                // A missing control group detaches the control rather than leaving it pointing at a group of the source form, but the
                // display then evaluates its conditions with AND where the lost group may have said OR
                AppLogService.error( "Forms import : control {} refers to the control group {} which is not part of the import, it is detached and its "
                        + "conditions are now combined with AND", control.getId( ), control.getIdControlGroup( ) );
                control.setIdControlGroup( 0 );
            }
            else
                if ( control.getIdControlGroup( ) > 0 )
                {
                    control.setIdControlGroup( mapIdControlGroup.get( control.getIdControlGroup( ) ) );
                }

            int oldId = control.getId( );
            _formDatabaseService.createControl( control );
            int newId = control.getId( );

            mapIdControls.put( oldId, newId );
        }

        for ( ControlMapping controlMapping : controlMappingList )
        {
            if ( !isUnresolvedReference( mapIdControls, controlMapping.getIdControl( ), "control mapping", "control" ) )
            {
                _formDatabaseService.createMappingControl( mapIdControls.get( controlMapping.getIdControl( ) ), controlMapping.getIdQuestion( ),
                        controlMapping.getValue( ) );
            }
        }
    }

    /**
     * Checks whether a reference carried by an imported element can be remapped to the newly created element.
     *
     * An element whose reference cannot be remapped does not belong to the imported form: it is dropped rather than created pointing at the source form.
     *
     * @param mapIds
     *            the old identifier to new identifier map
     * @param nOldId
     *            the identifier to remap
     * @param strElement
     *            the imported element, for the log
     * @param strReference
     *            the name of the reference, for the log
     * @return true when the reference cannot be remapped
     */
    protected boolean isUnresolvedReference( Map<Integer, Integer> mapIds, int nOldId, String strElement, String strReference )
    {
        if ( mapIds.containsKey( nOldId ) )
        {
            return false;
        }

        AppLogService.error( "Forms import : {} refers to the {} {} which is not part of the import, it is ignored", strElement, strReference, nOldId );

        return true;
    }

    private void updateGroupWithNewStep( List<Group> groupList, Map<Integer, Integer> mapIdSteps )
    {
        groupList.removeIf( group -> isUnresolvedReference( mapIdSteps, group.getIdStep( ), "group " + group.getId( ), "step" ) );

        for ( Group group : groupList )
        {
            group.setIdStep( mapIdSteps.get( group.getIdStep( ) ) );
        }
    }

    private void updateQuestionWithNewStep( List<Question> questionList, Map<Integer, Integer> mapIdSteps )
    {
        questionList.removeIf( question -> isUnresolvedReference( mapIdSteps, question.getIdStep( ), "question " + question.getId( ), "step" ) );

        for ( Question question : questionList )
        {
            question.setIdStep( mapIdSteps.get( question.getIdStep( ) ) );
        }
    }

    private void updateFormDisplayWithNewStep( List<FormDisplay> formDisplayList, Map<Integer, Integer> mapIdSteps )
    {
        formDisplayList.removeIf( formDisplay -> isUnresolvedReference( mapIdSteps, formDisplay.getStepId( ), "display " + formDisplay.getId( ), "step" ) );

        for ( FormDisplay formDisplay : formDisplayList )
        {
            formDisplay.setStepId( mapIdSteps.get( formDisplay.getStepId( ) ) );
        }
    }

    private void updateExportConfigWithNewQuestion( List<FormExportConfig> formExportConfigList, Map<Integer, Integer> mapIdQuestions )
    {
        formExportConfigList.removeIf( config -> {
            int idQuestion = NumberUtils.toInt( config.getField( ), -1 );
            return idQuestion != -1 && isUnresolvedReference( mapIdQuestions, idQuestion, "export config " + config.getId( ), "question" );
        } );

        for ( FormExportConfig config : formExportConfigList )
        {
            int idQuestion = NumberUtils.toInt( config.getField( ), -1 );
            if ( idQuestion != -1 )
            {
                config.setField( String.valueOf( mapIdQuestions.get( idQuestion ) ) );
            }
        }
    }

    private int updateControlWithNewQuestion( List<ControlMapping> controlMappingList, List<Control> controlList, Map<Integer, Integer> mapIdQuestions,
                                               Map<Integer, Integer> mapIdFields)
    {
        controlList.removeIf( control -> isControlUnresolved( control, mapIdQuestions ) );

        // a control kept with fewer questions than it had now checks only those, and may decide otherwise
        int nControlsNarrowed = 0;

        for ( Control control : controlList )
        {
            Set<Integer> newSetId = new HashSet<>( );
            Set<Integer> oldSetId = control.getListIdQuestion( );

            if ( oldSetId != null )
            {
                for ( Integer oldId : oldSetId )
                {
                    if ( !isUnresolvedReference( mapIdQuestions, oldId, "control " + control.getId( ), "question" ) )
                    {
                        newSetId.add( mapIdQuestions.get( oldId ) );
                    }
                }
            }
            control.setListIdQuestion( newSetId );

            if ( oldSetId != null && newSetId.size( ) < oldSetId.size( ) )
            {
                nControlsNarrowed++;
            }

            if ( ControlType.VALIDATION.getLabel( ).equals( control.getControlType( ) ) )
            {
                control.setIdControlTarget( mapIdQuestions.get( control.getIdControlTarget( ) ) );
            }

            if ( StringUtils.isNotEmpty( control.getValidatorName( ) ) ) {
                IValidator validator = EntryServiceManager.getInstance().getValidator( control.getValidatorName() );
                if (validator instanceof ICustomImportableControl)
                {
                    control.setValue( ((ICustomImportableControl) validator).getNewValidatorValue( control, mapIdFields ) );
                }
            }

        }
        controlMappingList.removeIf( controlMapping -> isUnresolvedReference( mapIdQuestions, controlMapping.getIdQuestion( ),
                "mapping of control " + controlMapping.getIdControl( ), "question" ) );

        for ( ControlMapping controlMapping : controlMappingList )
        {
            controlMapping.setIdQuestion( mapIdQuestions.get( controlMapping.getIdQuestion( ) ) );
        }

        return nControlsNarrowed;
    }

    /**
     * Checks whether a control keeps a meaning once imported.
     *
     * A control is dropped when its target question is missing, when every question it is attached to is missing, and when it is attached to no question at
     * all : the engine reads the first controlling question of a control without guarding against an empty list, so such a control would be persisted only to
     * break the screens that read it.
     *
     * @param control
     *            the imported control
     * @param mapIdQuestions
     *            the old question identifier to new question identifier map
     * @return true when the control has to be dropped
     */
    private boolean isControlUnresolved( Control control, Map<Integer, Integer> mapIdQuestions )
    {
        if ( ControlType.VALIDATION.getLabel( ).equals( control.getControlType( ) )
                && isUnresolvedReference( mapIdQuestions, control.getIdControlTarget( ), "control " + control.getId( ), "target question" ) )
        {
            return true;
        }

        if ( CollectionUtils.isEmpty( control.getListIdQuestion( ) ) )
        {
            AppLogService.error( "Forms import : control {} is attached to no question, it is ignored", control.getId( ) );

            return true;
        }

        return control.getListIdQuestion( ).stream( ).noneMatch( mapIdQuestions::containsKey );
    }

    private void updateFormDisplayWithNewQuestion( List<FormDisplay> formDisplayList, Map<Integer, Integer> mapIdQuestions )
    {
        formDisplayList.removeIf( formDisplay -> CompositeDisplayType.QUESTION.getLabel( ).equals( formDisplay.getCompositeType( ) )
                && isUnresolvedReference( mapIdQuestions, formDisplay.getCompositeId( ), "display " + formDisplay.getId( ), "question" ) );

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
        formDisplayList.removeIf( formDisplay -> CompositeDisplayType.GROUP.getLabel( ).equals( formDisplay.getCompositeType( ) )
                && isUnresolvedReference( mapIdGroup, formDisplay.getCompositeId( ), "display " + formDisplay.getId( ), "group" ) );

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
        controlList.removeIf( control -> ControlType.CONDITIONAL.getLabel( ).equals( control.getControlType( ) )
                && isUnresolvedReference( mapIdFormDisplay, control.getIdControlTarget( ), "control " + control.getId( ), "target display" ) );

        for ( Control control : controlList )
        {
            if ( ControlType.CONDITIONAL.getLabel( ).equals( control.getControlType( ) ) )
            {
                control.setIdControlTarget( mapIdFormDisplay.get( control.getIdControlTarget( ) ) );
            }
        }
    }

    private void updateTransitionWithNewStep( List<Transition> transitionList, Map<Integer, Integer> mapIdSteps )
    {
        transitionList.removeIf( transition -> isUnresolvedReference( mapIdSteps, transition.getFromStep( ), "transition " + transition.getId( ), "from step" )
                || isUnresolvedReference( mapIdSteps, transition.getNextStep( ), "transition " + transition.getId( ), "next step" ) );

        for ( Transition transition : transitionList )
        {
            transition.setFromStep( mapIdSteps.get( transition.getFromStep( ) ) );
            transition.setNextStep( mapIdSteps.get( transition.getNextStep( ) ) );
        }
    }

    protected abstract List<FormDisplay> getAllFormDisplays( int idForm, int idStep );
}
