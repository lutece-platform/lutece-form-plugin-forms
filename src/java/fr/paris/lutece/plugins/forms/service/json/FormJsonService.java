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
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import fr.paris.lutece.plugins.forms.util.FormsConstants;
import fr.paris.lutece.plugins.forms.business.FormCategoryHome;
import fr.paris.lutece.plugins.forms.business.FormCategory;
import fr.paris.lutece.plugins.forms.business.ControlGroup;
import fr.paris.lutece.plugins.forms.business.ControlGroupHome;

import org.apache.commons.lang3.StringUtils;

import com.fasterxml.jackson.core.JsonProcessingException;

import fr.paris.lutece.plugins.forms.business.Control;
import fr.paris.lutece.plugins.forms.business.ControlHome;
import fr.paris.lutece.plugins.forms.business.ControlMapping;
import fr.paris.lutece.plugins.forms.business.ControlType;
import fr.paris.lutece.plugins.forms.business.Form;
import fr.paris.lutece.plugins.forms.business.FormDisplay;
import fr.paris.lutece.plugins.forms.business.FormDisplayHome;
import fr.paris.lutece.plugins.forms.business.FormHome;
import fr.paris.lutece.plugins.forms.business.FormMessage;
import fr.paris.lutece.plugins.forms.business.FormMessageHome;
import fr.paris.lutece.plugins.forms.business.Group;
import fr.paris.lutece.plugins.forms.business.GroupHome;
import fr.paris.lutece.plugins.forms.business.Question;
import fr.paris.lutece.plugins.forms.business.QuestionHome;
import fr.paris.lutece.plugins.forms.business.Step;
import fr.paris.lutece.plugins.forms.business.StepHome;
import fr.paris.lutece.plugins.forms.business.Transition;
import fr.paris.lutece.plugins.forms.business.TransitionHome;
import fr.paris.lutece.plugins.forms.business.export.FormExportConfig;
import fr.paris.lutece.plugins.forms.business.export.FormExportConfigHome;
import fr.paris.lutece.plugins.forms.exception.FormJsonImportException;
import fr.paris.lutece.plugins.forms.service.IFormDatabaseService;
import fr.paris.lutece.plugins.genericattributes.business.Field;
import fr.paris.lutece.plugins.genericattributes.business.ReferenceItemFieldHome;
import fr.paris.lutece.plugins.referencelist.business.ReferenceItemHome;
import fr.paris.lutece.portal.service.i18n.I18nService;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.inject.spi.CDI;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;

/**
 * Json service to handle import/export
 */
@ApplicationScoped
public class FormJsonService extends AbstractFormJsonService
{
    private static final String PROPERTY_COPY_FORM_TITLE = "forms.copyForm.title";
    private static final String MESSAGE_IMPORT_WORKFLOW_LOST = "forms.import.report.workflowLost";
    private static final String MESSAGE_IMPORT_AVAILABILITY_LOST = "forms.import.report.availabilityLost";
    private static final String MESSAGE_IMPORT_LOGO_LOST = "forms.import.report.logoLost";
    /** {0} the name of the category the form was in */
    private static final String MESSAGE_IMPORT_CATEGORY_LOST = "forms.import.report.categoryLost";
    private static final String MESSAGE_IMPORT_CATEGORY_UNKNOWN = "forms.import.report.categoryUnknown";
    /** {0} the number of export columns left out */
    private static final String MESSAGE_IMPORT_EXPORT_COLUMNS_LEFT_OUT = "forms.import.report.exportColumnsLeftOut";

    /**
     * No-arg constructor required by CDI for client-proxy generation. The proxy
     * instance is never used as the target of business method calls — CDI routes
     * every invocation to the contextual instance built via the {@code @Inject}
     * constructor — so the {@code null} dependency passed up to the abstract
     * parent is unobservable at runtime.
     */
    protected FormJsonService( )
    {
        super( null );
    }

    /**
     * CDI constructor-injection entry point.
     *
     * @param formDatabaseService
     *            the database service
     */
    @Inject
    public FormJsonService( IFormDatabaseService formDatabaseService )
    {
        super( formDatabaseService );
    }

    /**
     * Returns the unique instance of the {@link FormJsonService} service.
     *
     * @return the singleton instance managed by the CDI container
     * @deprecated Use {@code @Inject } to obtain the {@link FormJsonService} instance.
     *             This method will be removed in future versions.
     */
    @Deprecated( since = "4.0", forRemoval = true )
    public static FormJsonService getInstance( )
    {
        return CDI.current( ).select( FormJsonService.class ).get( );
    }

    /**
     * Export the form as a Json Object.
     * 
     * @return
     * @throws JsonProcessingException
     */
    public String jsonExportForm( int idForm ) throws JsonProcessingException
    {
        FormJsonData jsonData = new FormJsonData( );
        Form form = FormHome.findByPrimaryKey( idForm );
        jsonData.setForm( form );
        // the category travels whole: its number designates another category, or none, in another instance
        jsonData.setCategory( form.getIdCategory( ) > 0 ? FormCategoryHome.findByPrimaryKey( form.getIdCategory( ) ) : null );
        // the logo is a file of this instance and is not exported: the flag lets the import say it was left behind
        jsonData.setLogoDropped( form.getLogo( ) != null );
        jsonData.getForm( ).setLogo( null );

        List<Step> stepList = StepHome.getStepsListByForm( idForm );
        jsonData.setStepList( stepList );
        jsonData.setGroupList( GroupHome.getGroupsListByIdStepList( stepList.stream( ).map( Step::getId ).collect( Collectors.toList( ) ) ) );

        List<Control> controlList = new ArrayList<>( );
        List<Question> questionList = QuestionHome.getListQuestionByIdForm( idForm );
        for ( Question question : questionList )
        {
            for ( Field field : question.getEntry( ).getFields( ) )
            {
                Integer idItem = ReferenceItemFieldHome.findIdItemByIdField( field.getIdField( ) );
                if ( idItem > 0 )
                {
                    field.setLinkedItem( ReferenceItemHome.findByPrimaryKey( idItem ) );
                }
            }
            controlList.addAll( ControlHome.getControlByQuestion( question.getId( ) ) );
        }
        List<ControlMapping> controlMappingList = new ArrayList<>( );
        for ( Control control : controlList )
        {
            controlMappingList.addAll( ControlHome.getControlMappingListByIdControl( control.getId( ) ) );
        }

        Set<Integer> listControlGroup = controlList.stream().map( Control::getIdControlGroup ).collect( Collectors.toSet() );
        List<ControlGroup> controlGroupList = ControlGroupHome.getControlGroupsListByIds( new ArrayList<>(listControlGroup) );

        jsonData.setQuestionList( questionList );
        jsonData.setControlList( controlList );
        jsonData.setControlGroupList( controlGroupList );
        jsonData.setControlMappingList( controlMappingList );
        jsonData.setControlDescriptionList( describeControls( controlList ) );

        jsonData.setTransitionList( TransitionHome.getTransitionsListFromForm( idForm ) );
        jsonData.setFormMessage( FormMessageHome.findByForm( idForm ) );
        jsonData.setFormDisplayList( FormDisplayHome.getFormDisplayByForm( idForm ) );

        jsonData.setFormExportConfigList( FormExportConfigHome.findByForm( idForm ) );

        return _objectMapper.writeValueAsString( jsonData );
    }

    /**
     * Import the form from a Json Object.
     * 
     * @throws FormJsonImportException
     *             if the JSON data lacks a key
     */
    @Transactional
    public void jsonImportForm( String json, Locale locale ) throws JsonProcessingException
    {
        jsonImportForm( json, locale, FormsConstants.DEFAULT_ID_VALUE );
    }

    /**
     * Imports a form, copy of an existing form whose files the questions keep
     *
     * @param json
     *            the JSON data of the form
     * @param locale
     *            the locale
     * @param nIdSourceForm
     *            the form copied (its questions' files are kept), or DEFAULT_ID_VALUE for a form imported from a file
     * @throws JsonProcessingException
     *             if the JSON data is invalid
     */
    @Transactional
    public void jsonImportForm( String json, Locale locale, int nIdSourceForm ) throws JsonProcessingException
    {
        jsonImportForm( json, nIdSourceForm, new ImportReport( locale ) );
    }

    /**
     * Imports a form, reporting what could not be carried
     *
     * @param json
     *            the JSON data of the form
     * @param nIdSourceForm
     *            the form copied (its questions' files are kept), or DEFAULT_ID_VALUE for a form imported from a file
     * @param report
     *            what the import could not carry
     * @throws JsonProcessingException
     *             if the JSON data is invalid
     */
    @Transactional
    public void jsonImportForm( String json, int nIdSourceForm, ImportReport report ) throws JsonProcessingException
    {
        FormJsonData jsonData = _objectMapper.readValue( json, FormJsonData.class );

        List<String> listMissingKeys = jsonData.findMissingKeys( );
        if ( !listMissingKeys.isEmpty( ) )
        {
            throw new FormJsonImportException( "Forms : the JSON data of the form lacks the keys " + listMissingKeys );
        }

        List<FormExportConfig> formExportConfigList = jsonData.getFormExportConfigList( );
        List<Step> stepList = jsonData.getStepList( );
        List<Group> groupList = jsonData.getGroupList( );
        List<Transition> transitionList = jsonData.getTransitionList( );
        List<Question> questionList = jsonData.getQuestionList( );
        List<FormDisplay> formDisplayList = jsonData.getFormDisplayList( );
        List<Control> controlList = jsonData.getControlList( );
        List<ControlMapping> controlMappingList = jsonData.getControlMappingList( );
        List<ControlGroup> controlGroupList = jsonData.getControlGroupList();

        // a new form holds no question yet: a control or an export column naming a question that is not in the data is left out and reported
        List<Control> listLeftOut = JsonImportReferences.pruneControls( controlList, controlMappingList, controlGroupList, questionList,
                formDisplayList, transitionList, Collections.emptySet( ) );
        int nExportColumnsLeftOut = JsonImportReferences.pruneExportConfigs( formExportConfigList, questionList );
        // nothing is written if the data is inconsistent in itself
        JsonImportReferences.checkReferences( stepList, groupList, transitionList, questionList, formDisplayList, controlList, controlMappingList,
                controlGroupList, formExportConfigList, Collections.emptySet( ) );

        int newIdForm = importForm( jsonData, report );
        report.setIdForm( newIdForm );
        reportControlsLeftOut( listLeftOut, jsonData.getControlDescriptionList( ), questionList, groupList, formDisplayList, report );
        reportControlsNotValid( controlList, questionList, groupList, formDisplayList, report );
        if ( nExportColumnsLeftOut > 0 )
        {
            report.add( MESSAGE_IMPORT_EXPORT_COLUMNS_LEFT_OUT, nExportColumnsLeftOut );
        }

        importSteps( newIdForm, stepList, groupList, transitionList, questionList, formDisplayList );
        importQuestions( newIdForm, questionList, controlList, controlMappingList, formDisplayList, formExportConfigList, nIdSourceForm, report );
        importGroups( groupList, formDisplayList );
        importFormDisplay( newIdForm, formDisplayList, controlList );
        importTransitions( transitionList, controlList );
        importControls( controlList, controlMappingList, controlGroupList );
        importFormExportConfig( newIdForm, formExportConfigList );
    }

    private int importForm( FormJsonData jsonData, ImportReport report )
    {
        Form form = jsonData.getForm( );
        FormMessage formMessage = jsonData.getFormMessage( );
        Object [ ] tabFormTitleCopy = {
                form.getTitle( ),
        };
        String strTitleCopyForm = I18nService.getLocalizedString( PROPERTY_COPY_FORM_TITLE, tabFormTitleCopy, report.getLocale( ) );
        if ( strTitleCopyForm != null )
        {
            form.setTitle( strTitleCopyForm );
        }

        // what the new form does not take over is said, so that the administrator sets it again before opening the form
        if ( form.getIdWorkflow( ) > 0 )
        {
            report.add( MESSAGE_IMPORT_WORKFLOW_LOST );
        }
        if ( form.getAvailabilityStartDate( ) != null || form.getAvailabilityEndDate( ) != null )
        {
            report.add( MESSAGE_IMPORT_AVAILABILITY_LOST );
        }
        if ( jsonData.isLogoDropped( ) )
        {
            report.add( MESSAGE_IMPORT_LOGO_LOST );
        }

        form.setIdWorkflow( 0 );
        form.setAvailabilityStartDate( null );
        form.setAvailabilityEndDate( null );
        form.setLogo( null );
        form.setIdCategory( categoryOfThisInstance( jsonData.getCategory( ), form.getIdCategory( ), report ) );
        FormHome.create( form );

        int newIdForm = form.getId( );

        formMessage.setIdForm( newIdForm );
        FormMessageHome.create( formMessage );

        return newIdForm;
    }

    /**
     * The identifier, in this instance, of the category the imported form was in. A code is not unique: the exported category is kept when it still
     * bears its code here, which is the case of a copy; otherwise the first category bearing that code stands for it. None bears it, and the form is
     * imported without a category rather than into one chosen by accident.
     *
     * @param category
     *            the category the exported form was in, null when it was in none or when the export predates the category field
     * @param nIdCategoryExported
     *            the category identifier the exported form carries
     * @param report
     *            what the import could not carry
     * @return the identifier of the category here, 0 for none
     */
    private static int categoryOfThisInstance( FormCategory category, int nIdCategoryExported, ImportReport report )
    {
        if ( category == null )
        {
            if ( nIdCategoryExported > 0 )
            {
                report.add( MESSAGE_IMPORT_CATEGORY_UNKNOWN );
            }

            return 0;
        }

        FormCategory categorySameId = FormCategoryHome.findByPrimaryKey( category.getId( ) );

        if ( categorySameId != null && StringUtils.equals( categorySameId.getCode( ), category.getCode( ) ) )
        {
            return categorySameId.getId( );
        }

        for ( FormCategory categoryHere : FormCategoryHome.getFormCategoryList( ) )
        {
            if ( StringUtils.equals( categoryHere.getCode( ), category.getCode( ) ) )
            {
                return categoryHere.getId( );
            }
        }

        report.add( MESSAGE_IMPORT_CATEGORY_LOST, category.getName( ) );

        return 0;
    }

    private void importFormExportConfig( int newIdForm, List<FormExportConfig> formExportConfigList )
    {
        for ( FormExportConfig config : formExportConfigList )
        {
            config.setIdForm( newIdForm );
            FormExportConfigHome.create( config );
        }
    }

    private void importTransitions( List<Transition> transitionList, List<Control> controlList )
    {
        Map<Integer, Integer> mapIdTransitions = new HashMap<>( );
        for ( Transition transition : transitionList )
        {
            int oldId = transition.getId( );
            TransitionHome.createWithoutPriorityCalculation( transition );

            int newId = transition.getId( );

            mapIdTransitions.put( oldId, newId );
        }
        updateControlWithNewTransition( controlList, mapIdTransitions );
    }

    private void updateControlWithNewTransition( List<Control> controlList, Map<Integer, Integer> mapIdTransitions )
    {
        for ( Control control : controlList )
        {
            if ( ControlType.TRANSITION.getLabel( ).equals( control.getControlType( ) ) )
            {
                control.setIdControlTarget( mapIdTransitions.get( control.getIdControlTarget( ) ) );
            }
        }
    }

    @Override
    protected List<FormDisplay> getAllFormDisplays( int idForm, int idStep )
    {
        return FormDisplayHome.getFormDisplayByForm( idForm );
    }
}
