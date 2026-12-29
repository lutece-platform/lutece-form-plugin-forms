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
package fr.paris.lutece.plugins.forms.web.admin;

import fr.paris.lutece.portal.service.security.AccessLoggerConstants;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import jakarta.inject.Inject;
import jakarta.inject.Named;
import jakarta.servlet.http.HttpServletRequest;

import org.apache.commons.lang3.BooleanUtils;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.math.NumberUtils;

import fr.paris.lutece.plugins.forms.business.CompositeDisplayType;
import fr.paris.lutece.plugins.forms.business.Form;
import fr.paris.lutece.plugins.forms.business.FormDisplay;
import fr.paris.lutece.plugins.forms.business.FormDisplayHome;
import fr.paris.lutece.plugins.forms.business.FormLayout;
import fr.paris.lutece.plugins.forms.business.Group;
import fr.paris.lutece.plugins.forms.business.Question;
import fr.paris.lutece.plugins.forms.business.Step;
import fr.paris.lutece.plugins.forms.service.FormBuilderException;
import fr.paris.lutece.plugins.forms.service.FormBuilderService;
import fr.paris.lutece.plugins.forms.service.IFormDatabaseService;
import fr.paris.lutece.plugins.forms.service.IFormDisplayService;
import fr.paris.lutece.plugins.forms.service.entrytype.EntryTypeCheckBox;
import fr.paris.lutece.plugins.forms.service.entrytype.EntryTypeComment;
import fr.paris.lutece.plugins.forms.service.entrytype.EntryTypeRadioButton;
import fr.paris.lutece.plugins.forms.service.entrytype.EntryTypeSelect;
import fr.paris.lutece.plugins.forms.service.entrytype.EntryTypeSelectOrder;
import fr.paris.lutece.plugins.forms.util.FormsConstants;
import fr.paris.lutece.plugins.forms.util.FormsEntryUtils;
import fr.paris.lutece.plugins.forms.web.entrytype.EntryTypeCommentDisplayService;
import fr.paris.lutece.plugins.forms.web.exception.CodeAlreadyExistsException;
import fr.paris.lutece.plugins.genericattributes.business.Entry;
import fr.paris.lutece.plugins.genericattributes.business.Field;
import fr.paris.lutece.plugins.genericattributes.service.entrytype.EntryTypeServiceManager;
import fr.paris.lutece.plugins.genericattributes.service.entrytype.IEntryTypeService;
import fr.paris.lutece.plugins.referencelist.service.ReferenceListService;
import fr.paris.lutece.portal.service.admin.AdminUserService;
import fr.paris.lutece.portal.service.file.FileService;
import fr.paris.lutece.portal.service.file.IFileStoreServiceProvider;
import fr.paris.lutece.portal.service.i18n.I18nService;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import fr.paris.lutece.portal.service.util.AppPathService;
import fr.paris.lutece.portal.web.cdi.mvc.Models;
import fr.paris.lutece.util.ReferenceList;
import fr.paris.lutece.util.url.UrlItem;

public abstract class AbstractFormQuestionJspBean extends AbstractJspBean
{
    private static final Logger LOGGER = LogManager.getLogger( );
    // The modification form of a group posts the id of the group as "id"
    private static final String PARAMETER_ID_GROUP_POSTED = "id";

    private static final long serialVersionUID = -8828358457153413756L;

    private static final Set<Class<?>> ENTRY_TYPE_USER_REF_LIST = Set.of(
            EntryTypeCheckBox.class, EntryTypeRadioButton.class, EntryTypeSelect.class, EntryTypeSelectOrder.class
    );

    // Actions
    protected static final String ACTION_CREATE_QUESTION = "createQuestion";
    protected static final String ACTION_CREATE_QUESTION_AND_MANAGE_ENTRIES = "createQuestionAndManageEntries";
    protected static final String ACTION_MODIFY_QUESTION = "modifyQuestion";
    protected static final String ACTION_MOVE_COMPOSITE = "moveComposite";
    protected static final String ACTION_REMOVE_COMPOSITE = "removeComposite";
    protected static final String ACTION_CREATE_GROUP = "createGroup";
    protected static final String ACTION_MODIFY_GROUP = "modifyGroup";
    protected static final String ACTION_DUPLICATE_QUESTION = "duplicateQuestion";
    protected static final String ACTION_SAVE_QUESTION = "saveQuestion";

    // Views
    protected static final String VIEW_CREATE_GROUP = "createGroup";
    protected static final String VIEW_MODIFY_GROUP = "modifyGroup";
    protected static final String VIEW_MOVE_COMPOSITE = "moveComposite";
    protected static final String VIEW_CREATE_QUESTION = "createQuestion";
    protected static final String VIEW_MODIFY_QUESTION = "modifyQuestion";
    protected static final String VIEW_CONFIRM_REMOVE_COMPOSITE = "getConfirmRemoveComposite";

    // Markers
    protected static final String MARK_ACTION = "action";
    private static final String MARK_WEBAPP_URL = "webapp_url";
    protected static final String MARK_LOCALE = "locale";
    private static final String MARK_LIST = "list";
    private static final String MARK_ENTRY_TYPE_SERVICE = "entryTypeService";
    private static final String MARK_FIELD_TOKEN = "field_token";
    private static final String MARK_LIST_PARAM_DEFAULT_VALUES = "list_param_default_values";
    private static final String MARK_GROUP_VALIDATED = "groupValidated";
    private static final String MARK_STEP_VALIDATED = "stepValidated";
    protected static final String MARK_ADD_FILE_COMMENT = "canAddFile";

    // Parameters
    private static final String PARAMETER_VALUE_VALIDATE_STEP = "validateStep";
    private static final String PARAMETER_VALUE_VALIDATE_GROUP = "validateGroup";

    // Errors Messages
    private static final String ERROR_ITERATION_NUMBER = "forms.error.group.iterationNumber";
    private static final String ERROR_QUESTION_NOT_CREATED = "forms.error.question.notCreated";
    private static final String ERROR_GROUP_NOT_CREATED = "forms.error.group.notCreated";
    private static final String ERROR_GROUP_NOT_UPDATED = "forms.error.group.notUpdated";
    protected static final String ERROR_STEP_OR_GROUP_NOT_VALIDATED = "forms.error.moveComposite.stepOrGroup.notvalidated";
    protected static final String ERROR_OCCURED_MOVING_COMPOSITE = "forms.error.moveComposite.notCompleted";
    protected static final String ERROR_DISPLAY_ORDER_NOT_VALID = "forms.error.moveComposite.displayOrder.notValid";
    protected static final String ERROR_QUESTION_CODE_ALREADY_EXISTS = "forms.error.question.codeAlreadyExists";
    protected static final String ERROR_CODE_EXISTS = " Provided code already exists ";

    // Warning messages
    protected static final String WARNING_CONFIRM_REMOVE_QUESTION = "forms.warning.deleteComposite.confirmRemoveQuestion";
    protected static final String WARNING_CONFIRM_REMOVE_GROUP_ANY_QUESTIONS = "forms.warning.deleteComposite.confirmRemoveGroup";

    // Infos Messages
    protected static final String INFO_QUESTION_DUPLICATED = "forms.info.question.duplicated";
    private static final String INFO_GROUP_UPDATED = "forms.info.group.updated";
    private static final String INFO_GROUP_CREATED = "forms.info.group.created";
    protected static final String INFO_QUESTION_CREATED = "forms.info.question.created";
    protected static final String INFO_QUESTION_UPDATED = "forms.info.question.updated";
    protected static final String INFO_DELETE_COMPOSITE_SUCCESSFUL = "forms.info.deleteComposite.successful";
    protected static final String INFO_MOVE_COMPOSITE_SUCCESSFUL = "forms.info.moveComposite.successful";

    // Properties
    private static final String PROPERTY_CREATE_COMMENT_TITLE = "forms.create_Question.titleComment";
    private static final String PROPERTY_CREATE_QUESTION_TITLE = "forms.create_Question.titleQuestion";
    private static final String PROPERTY_MODIFY_COMMENT_TITLE = "forms.modify_entry.titleComment";
    private static final String PROPERTY_MODIFY_QUESTION_TITLE = "forms.modify_entry.titleQuestion";
    private static final String PROPERTY_MOVE_GROUP_TITLE = "forms.moveComposite.group.title";
    private static final String PROPERTY_MOVE_QUESTION_TITLE = "forms.moveComposite.question.title";
    private static final String PROPERTY_COLUMN_LABEL = "forms.form_builder.column";

    protected static final String PARAMETER_DISPLAY_COLUMN = "display_column";
    private static final String MARK_LIST_COLUMNS = "list_columns";
    private static final String MARK_DISPLAY_COLUMN = "display_column";

    private static final String GROUP_VALIDATION_ATTRIBUTES_PREFIX = "forms.model.entity.group.attribute.";
    private static final String ENTRY_COMMENT_TITLE = "forms.manage_questions.type.comment.title";

    // Others
    protected static final int INTEGER_MINUS_ONE = -1;

    @Inject
    @Named( "defaultDatabaseFileStoreProvider" )
    protected IFileStoreServiceProvider _fileStoreProvider;

    @Inject
    protected FormBuilderService _formBuilderService;

    private IFormDatabaseService _formDatabaseService;
    private IFormDisplayService _formDisplayService;

    protected Group _group;
    protected Step _step;
    protected Entry _entry;
    protected Question _question;
    protected FormDisplay _formDisplay;
    protected int _nIdParentSelected = 0;
    protected int _nIdStepTarget;
    protected int _nIdParentTarget;

    /**
     * Perform the Question creation with its Entry
     * 
     * @param request
     *            The HTTP request
     * @param viewManageQuestions
     *            The manage questions view
     * @param errorReturnUrl
     *            The URL to go to after displaying an error message
     * @return The URL to display error message after performing the action or null if no error occurred
     */
    protected String processQuestionCreation( HttpServletRequest request, String viewManageQuestions, String errorReturnUrl ) throws CodeAlreadyExistsException
    {
        int nIdStep = NumberUtils.toInt( request.getParameter( FormsConstants.PARAMETER_ID_STEP ), INTEGER_MINUS_ONE );
        int nParentGroup = NumberUtils.toInt( request.getParameter( FormsConstants.PARAMETER_ID_DISPLAY_PARENT ), 0 );
        int nIdType = NumberUtils.toInt( request.getParameter( FormsConstants.PARAMETER_ID_ENTRY_TYPE ), INTEGER_MINUS_ONE );

        if ( ( _step == null ) || nIdStep != _step.getId( ) )
        {
            _step = getFormDatabaseService( ).findStepByPrimaryKey( nIdStep );
        }

        // A missing or invalid parameter: back to the list of forms
        if ( _step == null || nIdType == INTEGER_MINUS_ONE )
        {
            addError( ERROR_QUESTION_NOT_CREATED, getLocale( ) );
            return getJspManageForm( request );
        }

        _entry = FormsEntryUtils.createEntryByType( nIdType );

        if ( _entry == null )
        {
            // the caller redirects to the returned URL: back to the questions of the step
            addError( ERROR_QUESTION_NOT_CREATED, getLocale( ) );
            return getManageQuestionsUrl( request, viewManageQuestions, nIdStep );
        }

        String strError = EntryTypeServiceManager.getEntryTypeService( _entry ).getRequestData( _entry, request, getLocale( ), errorReturnUrl );

        if ( strError != null )
        {
            return strError;
        }

        _entry.setIdResource( _step.getIdForm( ) );
        _entry.setResourceType( Form.RESOURCE_TYPE );

        // Check the code before creating the entry: an entry created with a duplicate code would be left without question
        if ( StringUtils.isNotEmpty( _entry.getCode( ) ) && checkCodeAlreadyExists( _entry.getCode( ), _step.getIdForm( ), INTEGER_MINUS_ONE ) )
        {
            throw new CodeAlreadyExistsException( _entry.getCode( ) );
        }

        // The entry, its fields, the question and its display are created in one transaction under the lock of the step: when the step is removed
        // meanwhile (with its form) the creation is refused and nothing is left behind
        try
        {
            FormDisplay display = createUnderStepLock( request, nIdStep, ( ) -> createQuestionAndDisplay( nIdStep, nParentGroup ) );
            if ( display == null )
            {
                return getManageQuestionsUrl( request, viewManageQuestions, nIdStep );
            }
        }
        catch( CodeAlreadyExistsRuntimeException e )
        {
            throw (CodeAlreadyExistsException) e.getCause( );
        }
        logAdminAction( AccessLoggerConstants.EVENT_TYPE_CREATE, "forms.createQuestion", Map.of( "id_form", _step.getIdForm( ), "id_step", _step.getId( ), "id_question", _question.getId( ) ) );
        return null;
    }

    /**
     * Creates the entry, its fields, the question and returns the display to create for it. To be run under the lock of the step.
     *
     * @param nIdStep
     *            the step of the question
     * @param nParentGroup
     *            the parent display of the question
     * @return the display of the question, null if the question was not created
     */
    private FormDisplay createQuestionAndDisplay( int nIdStep, int nParentGroup )
    {
        getFormDatabaseService( ).createEntry( _entry );

        // If the entry code is empty, provide a new one
        if ( StringUtils.isEmpty( _entry.getCode( ) ) )
        {
            _entry.setCode( "question_" + _entry.getIdEntry( ) );
        }

        if ( checkCodeAlreadyExists( _entry.getCode( ), _step.getIdForm( ), _entry.getIdEntry( ) ) )
        {
            // rolls the creation back
            throw new CodeAlreadyExistsRuntimeException( new CodeAlreadyExistsException( _entry.getCode( ) ) );
        }

        getFormDatabaseService( ).updateEntry( _entry );

        if ( _entry.getFields( ) != null )
        {
            for ( Field field : _entry.getFields( ) )
            {
                field.setParentEntry( _entry );
                getFormDatabaseService( ).createField( field );
            }
        }

        _question = new Question( );
        String strTitle = buildQuestionTitle( _entry );
        _question.setTitle( strTitle );
        _question.setColumnTitle( strTitle );
        _question.setCode( _entry.getCode( ) );
        _question.setDescription( _entry.getComment( ) );
        _question.setIdEntry( _entry.getIdEntry( ) );
        _question.setIdStep( nIdStep );

        getFormDatabaseService( ).createQuestion( _question );

        if ( _question.getId( ) == INTEGER_MINUS_ONE )
        {
            return null;
        }
        FormDisplay formDisplay = new FormDisplay( );
        formDisplay.setFormId( _step.getIdForm( ) );
        formDisplay.setStepId( nIdStep );
        formDisplay.setParentId( nParentGroup );
        formDisplay.setCompositeId( _question.getId( ) );
        formDisplay.setCompositeType( CompositeDisplayType.QUESTION.getLabel( ) );
        formDisplay.setDepth( getFormDisplayService( ).getDisplayDepthFromParent( nParentGroup ) );
        return formDisplay;
    }

    /**
     * The URL of the questions of a step
     *
     * @param request
     *            the request
     * @param viewManageQuestions
     *            the view of the questions
     * @param nIdStep
     *            the step
     * @return the absolute URL
     */
    private String getManageQuestionsUrl( HttpServletRequest request, String viewManageQuestions, int nIdStep )
    {
        // an absolute URL: a relative one is resolved by the browser against the path of the controller (path doubled, 404)
        UrlItem url = new UrlItem( AppPathService.getBaseUrl( request ) + getViewFullUrl( viewManageQuestions ) );
        url.addParameter( FormsConstants.PARAMETER_ID_STEP, nIdStep );
        return url.getUrl( );
    }

    /**
     * Perform the entry modification
     * 
     * @param request
     *            The HTTP request
     * @param errorReturnUrl
     *            The URL to go to after displaying an error message
     * @return The URL to go after performing the action
     */
    protected String processQuestionUpdate( HttpServletRequest request, String errorReturnUrl ) throws CodeAlreadyExistsException
    {
        String strIdStep = request.getParameter( FormsConstants.PARAMETER_ID_STEP );
        int nIdStep = NumberUtils.toInt( strIdStep, INTEGER_MINUS_ONE );

        if ( _step == null || _step.getId( ) != nIdStep )
        {
            _step = getFormDatabaseService( ).findStepByPrimaryKey( nIdStep );
        }

        String strIdQuestion = request.getParameter( FormsConstants.PARAMETER_ID_QUESTION );
        int nIdQuestion = NumberUtils.toInt( strIdQuestion, INTEGER_MINUS_ONE );
        if ( _question == null || _question.getId( ) != nIdQuestion )
        {
            _question = getFormDatabaseService( ).findQuestionByPrimaryKey( nIdQuestion );
        }

        // A missing, invalid or unknown step or question: back to the list of forms
        if ( _step == null || _question == null )
        {
            return getJspManageForm( request );
        }

        int nIdEntry = _question.getIdEntry( );
        _entry = getFormDatabaseService( ).findEntryByPrimaryKey( nIdEntry );

        String strError = EntryTypeServiceManager.getEntryTypeService( _entry ).getRequestData( _entry, request, getLocale( ), errorReturnUrl );

        if ( strError != null )
        {
            return strError;
        }

        if ( checkCodeAlreadyExists( _entry.getCode( ), _step.getIdForm( ), _entry.getIdEntry( ) ) )
        {
            throw new CodeAlreadyExistsException( _entry.getCode( ) );
        }

        getFormDatabaseService( ).updateEntry( _entry );

        if ( _entry.getFields( ) != null )
        {
            for ( Field field : _entry.getFields( ) )
            {
                // Check if the field already exists in the database
                Field fieldStored = getFormDatabaseService( ).findFieldByPrimaryKey( field.getIdField( ) );

                if ( fieldStored != null )
                {
                    // If it exists, update
                    getFormDatabaseService( ).updateField( field );
                }
                else
                {
                    // If it does not exist, create
                    getFormDatabaseService( ).createField( field );
                }
            }
        }

        String strTitle = buildQuestionTitle( _entry );
        _question.setTitle( strTitle );
        _question.setCode( _entry.getCode( ) );
        _question.setDescription( _entry.getComment( ) );
        // The question screens do not post the multiview column order: keep the stored one (set by the multiview configuration)
        Question storedQuestion = getFormDatabaseService( ).findQuestionByPrimaryKey( _question.getId( ) );
        int nStoredMultiviewOrder = ( storedQuestion != null ) ? storedQuestion.getMultiviewColumnOrder( ) : _question.getMultiviewColumnOrder( );
        _question.setMultiviewColumnOrder( NumberUtils.toInt( request.getParameter( FormsConstants.PARAMETER_MULTIVIEW_ORDER ), nStoredMultiviewOrder ) );
        getFormDatabaseService( ).updateQuestion( _question );
        applyColumnChoiceUnderStepLock( request, findDisplayOfComposite( _step.getIdForm( ), _question.getId( ), CompositeDisplayType.QUESTION ) );
        logAdminAction( AccessLoggerConstants.EVENT_TYPE_MODIFY, "forms.modifyQuestion", Map.of( "id_form", _step.getIdForm( ), "id_step", _step.getId( ), "id_question", _question.getId( ) ) );
        return null;

    }

    /**
     * Builds a non-null title for a question from its backing entry. Comment entries use the dedicated localized label,
     * other entries use their own title and fall back to their code when the title is blank. This guarantees a non-null
     * value for the mandatory forms_question.title column whatever the entry type.
     *
     * @param entry
     *            the entry backing the question
     * @return a non-null question title
     */
    private String buildQuestionTitle( Entry entry )
    {
        if ( Boolean.TRUE.equals( entry.getEntryType( ).getComment( ) ) )
        {
            return I18nService.getLocalizedString( ENTRY_COMMENT_TITLE, getLocale( ) );
        }

        return StringUtils.defaultString( StringUtils.defaultIfBlank( entry.getTitle( ), entry.getCode( ) ) );
    }

    protected String createGroup( HttpServletRequest request, String viewReturnOk )
    {
        int nIdStep = NumberUtils.toInt( request.getParameter( FormsConstants.PARAMETER_ID_STEP ), FormsConstants.DEFAULT_ID_VALUE );
        int nParentGroup = NumberUtils.toInt( request.getParameter( FormsConstants.PARAMETER_ID_DISPLAY_PARENT ), 0 );

        if ( _step == null || nIdStep != _step.getId( ) )
        {
            _step = getFormDatabaseService( ).findStepByPrimaryKey( nIdStep );
        }

        _group = ( _group != null ) ? _group : new Group( );
        populate( _group, request );
        _group.setLayout( FormLayout.normalize( _group.getLayout( ) ) );

        if ( !validateGroup( ) )
        {
            return redirect( request, VIEW_CREATE_GROUP, FormsConstants.PARAMETER_ID_DISPLAY_PARENT, nParentGroup );
        }

        // The group and its display are created in one transaction under the lock of the step: when the step is removed meanwhile (with its form)
        // the creation is refused and no group is left behind
        FormDisplay templateDisplay = createUnderStepLock( request, nIdStep, ( ) -> {
            getFormDatabaseService( ).createGroup( _group );
            if ( _group.getId( ) == INTEGER_MINUS_ONE )
            {
                return null;
            }
            FormDisplay display = new FormDisplay( );
            display.setFormId( _step.getIdForm( ) );
            display.setStepId( nIdStep );
            display.setParentId( nParentGroup );
            display.setCompositeId( _group.getId( ) );
            display.setCompositeType( CompositeDisplayType.GROUP.getLabel( ) );
            display.setDepth( getFormDisplayService( ).getDisplayDepthFromParent( nParentGroup ) );
            return display;
        } );

        if ( templateDisplay == null || templateDisplay.getId( ) == INTEGER_MINUS_ONE )
        {
            addError( ERROR_GROUP_NOT_CREATED, getLocale( ) );
        }
        else
        {
            logAdminAction( AccessLoggerConstants.EVENT_TYPE_CREATE, "forms.createGroup", Map.of( "id_form", _step.getIdForm( ), "id_step", _step.getId( ), "id_group", _group.getId( ) ) );
            addInfo( INFO_GROUP_CREATED, getLocale( ) );
        }
        return redirect( request, viewReturnOk, FormsConstants.PARAMETER_ID_STEP, _step.getId( ) );
    }

    protected String modifyGroup( HttpServletRequest request, String viewReturnOk )
    {
        int nIdStep = NumberUtils.toInt( request.getParameter( FormsConstants.PARAMETER_ID_STEP ), INTEGER_MINUS_ONE );

        if ( _step == null || nIdStep != _step.getId( ) )
        {
            _step = getFormDatabaseService( ).findStepByPrimaryKey( nIdStep );
        }

        if ( _step == null )
        {
            return redirectToViewManageForm( request );
        }

        // The group to update is the one posted by the form (not the last one displayed in the session); it must belong to the posted step, whose
        // form has been checked
        int nIdGroup = NumberUtils.toInt( request.getParameter( PARAMETER_ID_GROUP_POSTED ), INTEGER_MINUS_ONE );
        Group groupPosted = ( nIdGroup == INTEGER_MINUS_ONE ) ? null : getFormDatabaseService( ).findGroupByPrimaryKey( nIdGroup );

        if ( groupPosted == null || groupPosted.getIdStep( ) != _step.getId( ) )
        {
            return redirectToViewManageForm( request );
        }

        _group = groupPosted;
        populate( _group, request );
        _group.setLayout( FormLayout.normalize( _group.getLayout( ) ) );
        _group.setId( nIdGroup );
        _group.setIdStep( _step.getId( ) );

        if ( !validateGroup( ) )
        {
            return redirectView( request, VIEW_MODIFY_GROUP );
        }

        getFormDatabaseService( ).updateGroup( _group );

        if ( _group.getId( ) == INTEGER_MINUS_ONE )
        {
            addError( ERROR_GROUP_NOT_UPDATED, getLocale( ) );
        }
        else
        {
            applyColumnChoiceUnderStepLock( request, findDisplayOfComposite( _step.getIdForm( ), _group.getId( ), CompositeDisplayType.GROUP ) );
            logAdminAction( AccessLoggerConstants.EVENT_TYPE_MODIFY, "forms.modifyGroup", Map.of( "id_form", _step.getIdForm( ), "id_step", _step.getId( ), "id_group", _group.getId( ) ) );
            addInfo( INFO_GROUP_UPDATED, getLocale( ) );
        }

        return redirect( request, viewReturnOk, FormsConstants.PARAMETER_ID_STEP, _step.getId( ) );
    }

    protected Models initCreateGroupModel( HttpServletRequest request )
    {
        int nIdStep = NumberUtils.toInt( request.getParameter( FormsConstants.PARAMETER_ID_STEP ), FormsConstants.DEFAULT_ID_VALUE );
        _nIdParentSelected = NumberUtils.toInt( request.getParameter( FormsConstants.PARAMETER_ID_DISPLAY_PARENT ), 0 );

        if ( ( _step == null ) || ( nIdStep != FormsConstants.DEFAULT_ID_VALUE && nIdStep != _step.getId( ) ) )
        {
            _step = getFormDatabaseService( ).findStepByPrimaryKey( nIdStep );
        }

        if ( ( _step == null ) )
        {
            return null;
        }

        _group = new Group( );
        _group.setIterationMin( NumberUtils.INTEGER_ONE );
        _group.setIterationMax( NumberUtils.INTEGER_ONE );

        Models model = getRequestModel( );
        model.put( FormsConstants.MARK_STEP, _step );
        model.put( FormsConstants.MARK_GROUP, _group );
        model.put( FormsConstants.MARK_ID_PARENT, _nIdParentSelected );
        putColumnChoice( model, _step.getId( ), _nIdParentSelected,
                NumberUtils.toInt( request.getParameter( PARAMETER_DISPLAY_COLUMN ), FormLayout.FIRST_COLUMN ) );

        return model;
    }

    protected Models initModifyGroupModel( HttpServletRequest request )
    {
        int nIdStep = NumberUtils.toInt( request.getParameter( FormsConstants.PARAMETER_ID_STEP ), FormsConstants.DEFAULT_ID_VALUE );
        int nIdGroup = NumberUtils.toInt( request.getParameter( FormsConstants.PARAMETER_ID_GROUP ), FormsConstants.DEFAULT_ID_VALUE );

        if ( _step == null || ( nIdStep != FormsConstants.DEFAULT_ID_VALUE && nIdStep != _step.getId( ) ) )
        {
            _step = getFormDatabaseService( ).findStepByPrimaryKey( nIdStep );
        }

        if ( _step == null )
        {
            return null;
        }

        if ( _group == null || ( nIdGroup != FormsConstants.DEFAULT_ID_VALUE && _group.getId( ) != nIdGroup ) )
        {
            _group = getFormDatabaseService( ).findGroupByPrimaryKey( nIdGroup );
        }

        Models model = getRequestModel( );
        model.put( FormsConstants.MARK_STEP, _step );
        model.put( FormsConstants.MARK_GROUP, _group );
        if ( _group != null )
        {
            putColumnChoice( model, findDisplayOfComposite( _step.getIdForm( ), _group.getId( ), CompositeDisplayType.GROUP ) );
        }

        return model;
    }

    protected Models initCreateQuestionModel( HttpServletRequest request )
    {
        int nIdStep = NumberUtils.toInt( request.getParameter( FormsConstants.PARAMETER_ID_STEP ), INTEGER_MINUS_ONE );
        int nIdTypeEntry = NumberUtils.toInt( request.getParameter( FormsConstants.PARAMETER_BUTTON_TYPE_ENTRY ), INTEGER_MINUS_ONE );
        _nIdParentSelected = NumberUtils.toInt( request.getParameter( FormsConstants.PARAMETER_ID_DISPLAY_PARENT ), 0 );

        // A missing or invalid parameter: the caller redirects to the list of forms
        if ( nIdStep == INTEGER_MINUS_ONE || nIdTypeEntry == INTEGER_MINUS_ONE )
        {
            return null;
        }

        _step = getFormDatabaseService( ).findStepByPrimaryKey( nIdStep );
        if ( _step == null )
        {
            return null;
        }

        _entry = FormsEntryUtils.createEntryByType( nIdTypeEntry );

        if ( _entry == null )
        {
            return null;
        }

        _entry.setIdResource( _step.getIdForm( ) );
        _entry.setResourceType( Form.RESOURCE_TYPE );

        ReferenceList listParamDefaultValues = new ReferenceList( );

        IEntryTypeService entryTypeService = EntryTypeServiceManager.getEntryTypeService( _entry );

        Models model = getRequestModel( );
        model.put( FormsConstants.MARK_ENTRY, _entry );
        model.put( FormsConstants.MARK_STEP, _step );
        model.put( FormsConstants.MARK_ID_PARENT, _nIdParentSelected );
        model.put( MARK_WEBAPP_URL, AppPathService.getBaseUrl( request ) );
        model.put( MARK_LOCALE, AdminUserService.getLocale( request ).getLanguage( ) );
        model.put( MARK_LIST_PARAM_DEFAULT_VALUES, listParamDefaultValues );
        model.put( MARK_ENTRY_TYPE_SERVICE, entryTypeService );
        putColumnChoice( model, _step.getId( ), _nIdParentSelected,
                NumberUtils.toInt( request.getParameter( PARAMETER_DISPLAY_COLUMN ), FormLayout.FIRST_COLUMN ) );

        if ( Boolean.TRUE.equals( _entry.getEntryType( ).getComment( ) ) )
        {
            setPageTitleProperty( PROPERTY_CREATE_COMMENT_TITLE );
        }
        else
        {
            setPageTitleProperty( PROPERTY_CREATE_QUESTION_TITLE );
        }

        model.put( FormsConstants.MARK_ANONYMIZATION_HELP, entryTypeService.getAnonymizationHelpMessage( request.getLocale( ) ) );

        if ( canUseReferenceList( entryTypeService ) )
        {
            model.put( FormsConstants.MARK_REFERENCE_LIST_SELECT, ReferenceListService.getInstance( ).getReferencesList( ) );
        }
        return model;
    }

    protected Models initModifyQuestionModel( HttpServletRequest request )
    {
        String strIdStep = request.getParameter( FormsConstants.PARAMETER_ID_STEP );

        if ( StringUtils.isNotEmpty( strIdStep ) )
        {
            int nIdStep = NumberUtils.toInt( strIdStep, INTEGER_MINUS_ONE );

            if ( ( _step == null ) || ( _step.getId( ) != nIdStep ) )
            {
                _step = getFormDatabaseService( ).findStepByPrimaryKey( nIdStep );
            }
        }

        int nIdQuestion = NumberUtils.toInt( request.getParameter( FormsConstants.PARAMETER_ID_QUESTION ), INTEGER_MINUS_ONE );

        _question = getFormDatabaseService( ).findQuestionByPrimaryKey( nIdQuestion );

        // A missing, invalid or unknown question: the caller redirects to the list of forms
        if ( _question == null || _step == null )
        {
            return null;
        }

        _entry = getFormDatabaseService( ).findEntryByPrimaryKey( _question.getIdEntry( ) );

        List<Field> listField = new ArrayList<>( _entry.getFields( ).size( ) );

        for ( Field field : _entry.getFields( ) )
        {
            field = getFormDatabaseService( ).findFieldByPrimaryKey( field.getIdField( ) );
            listField.add( field );
        }

        _entry.setFields( listField );

        IEntryTypeService entryTypeService = EntryTypeServiceManager.getEntryTypeService( _entry );

        Models model = getRequestModel( );
        model.put( FormsConstants.MARK_ENTRY, _entry );
        model.put( FormsConstants.MARK_STEP, _step );
        model.put( FormsConstants.MARK_QUESTION, _question );

        model.put( MARK_LIST, _entry.getFields( ) );
        model.put( MARK_WEBAPP_URL, AppPathService.getBaseUrl( request ) );
        model.put( MARK_LOCALE, AdminUserService.getLocale( request ).getLanguage( ) );
        model.put( MARK_ENTRY_TYPE_SERVICE, EntryTypeServiceManager.getEntryTypeService( _entry ) );
        model.put( MARK_FIELD_TOKEN, getSecurityToken( request, ModifyEntryJspBean.TOKEN_ACTION_MOVE_FIELD ) );
        putColumnChoice( model, findDisplayOfComposite( _step.getIdForm( ), _question.getId( ), CompositeDisplayType.QUESTION ) );

        if ( Boolean.TRUE.equals( _entry.getEntryType( ).getComment( ) ) )
        {
            setPageTitleProperty( PROPERTY_MODIFY_COMMENT_TITLE );
        }
        else
        {
            setPageTitleProperty( PROPERTY_MODIFY_QUESTION_TITLE );
        }

        model.put( FormsConstants.MARK_ANONYMIZATION_HELP, entryTypeService.getAnonymizationHelpMessage( request.getLocale( ) ) );

        if ( entryTypeService instanceof EntryTypeComment )
        {
            Field fieldFile = _entry.getFieldByCode( IEntryTypeService.FIELD_DOWNLOADABLE_FILE );
            if ( fieldFile != null )
            {
                Map<String, String> additionnalData = new HashMap<>( );
                additionnalData.put( FileService.PARAMETER_RESOURCE_ID, String.valueOf( _entry.getIdResource( ) ) );
                additionnalData.put( FileService.PARAMETER_RESOURCE_TYPE, Form.RESOURCE_TYPE );
                additionnalData.put( FileService.PARAMETER_PROVIDER, _fileStoreProvider.getName( ) );

                model.put( EntryTypeCommentDisplayService.MARK_FILENAME, fieldFile.getTitle( ) );
                model.put( EntryTypeCommentDisplayService.MARK_URL_DOWNLOAD_BO,
                        _fileStoreProvider.getFileDownloadUrlBO( fieldFile.getValue( ), additionnalData ) );
            }
        }

        if ( canUseReferenceList( entryTypeService ) )
        {
            model.put( FormsConstants.MARK_REFERENCE_LIST_SELECT, ReferenceListService.getInstance( ).getReferencesList( ) );
        }

        return model;
    }

    protected Models initMoveCompositeModel( HttpServletRequest request )
    {
        Models model = getRequestModel( );

        int nIdDisplay = NumberUtils.toInt( request.getParameter( FormsConstants.PARAMETER_ID_DISPLAY ), INTEGER_MINUS_ONE );
        if ( nIdDisplay == INTEGER_MINUS_ONE )
        {
            return null;
        }

        if ( _formDisplay == null || _formDisplay.getId( ) != nIdDisplay )
        {
            _formDisplay = getFormDatabaseService( ).findDisplayByPrimaryKey( nIdDisplay );
        }

        model.put( FormsConstants.MARK_STEP, _step );
        model.put( FormsConstants.MARK_DISPLAY, _formDisplay );
        model.put( FormsConstants.MARK_DISPLAY_TITLE, getFormDisplayService( ).getDisplayTitle( _formDisplay ) );
        if ( _formDisplay.getCompositeType( ).equalsIgnoreCase( CompositeDisplayType.GROUP.getLabel( ) ) )
        {
            setPageTitleProperty( PROPERTY_MOVE_GROUP_TITLE );
        }
        else
            if ( _formDisplay.getCompositeType( ).equalsIgnoreCase( CompositeDisplayType.QUESTION.getLabel( ) ) )
            {
                setPageTitleProperty( PROPERTY_MOVE_QUESTION_TITLE );
            }

        boolean bStepValidated = false;
        boolean bGroupValidated = false;
        String strIsStepValidated = request.getParameter( FormsConstants.PARAMETER_STEP_VALIDATED );
        if ( StringUtils.isNotBlank( strIsStepValidated ) )
        {
            bStepValidated = BooleanUtils.toBoolean( strIsStepValidated );
        }

        String strIsGroupValidated = request.getParameter( FormsConstants.PARAMETER_GROUP_VALIDATED );
        if ( StringUtils.isNotBlank( strIsGroupValidated ) )
        {
            bGroupValidated = BooleanUtils.toBoolean( strIsGroupValidated );
        }

        String strValidateButtonValue = request.getParameter( "view_moveComposite" );
        boolean bIsValidationButtonUsed = StringUtils.isNotBlank( strValidateButtonValue );

        if ( bIsValidationButtonUsed )
        {

            if ( PARAMETER_VALUE_VALIDATE_STEP.equals( strValidateButtonValue ) )
            {
                bStepValidated = true;
                bGroupValidated = false;
            }
            else
                if ( PARAMETER_VALUE_VALIDATE_GROUP.equals( strValidateButtonValue ) && bStepValidated )
                {
                    bGroupValidated = true;
                }
        }
        else
        {
            bStepValidated = true;
            bGroupValidated = true;
        }

        int nIdStepTarget = NumberUtils.toInt( request.getParameter( FormsConstants.PARAMETER_ID_STEP ), -1 );
        if ( bStepValidated )
        {
            if ( nIdStepTarget == INTEGER_MINUS_ONE )
            {
                nIdStepTarget = _formDisplay.getStepId( );
            }
            _nIdStepTarget = nIdStepTarget;
        }

        if ( nIdStepTarget == INTEGER_MINUS_ONE )
        {
            return null;

        }

        int nTargetPosition = _formDisplay.getDisplayOrder( );
        int nIdParentTarget = NumberUtils.toInt( request.getParameter( FormsConstants.PARAMETER_ID_PARENT ), -1 );
        if ( bGroupValidated )
        {
            if ( nIdParentTarget == INTEGER_MINUS_ONE )
            {
                nIdParentTarget = _formDisplay.getParentId( );
            }
            _nIdParentTarget = nIdParentTarget;
        }

        ReferenceList listStepGroups = getFormDisplayService( ).getTargetGroupDisplayListByStep( nIdStepTarget, _formDisplay, getLocale( ) );

        boolean bMoveToDifferentGroup = ( ( _formDisplay.getParentId( ) != nIdParentTarget ) || ( _formDisplay.getStepId( ) != nIdStepTarget ) );
        int nLayout = getFormDisplayService( ).getContainerLayout( nIdStepTarget, nIdParentTarget );
        int nColumnTarget = FormLayout.normalizeColumn(
                NumberUtils.toInt( request.getParameter( PARAMETER_DISPLAY_COLUMN ), bMoveToDifferentGroup ? FormLayout.FIRST_COLUMN : _formDisplay.getDisplayColumn( ) ),
                nLayout );
        ReferenceList listAvailablePositionsInParentGroup = getFormDisplayService( ).getListAvailablePositionsInColumn( nIdStepTarget, nIdParentTarget,
                nColumnTarget, _formDisplay, getLocale( ) );

        if ( bIsValidationButtonUsed )
        {
            nTargetPosition = listAvailablePositionsInParentGroup.size( );
        }
        else
        {
            nTargetPosition = getFormDisplayService( ).getPositionInColumn( _formDisplay );
        }

        model.put( MARK_LIST_COLUMNS, getColumnReferenceList( nLayout ) );
        model.put( MARK_DISPLAY_COLUMN, nColumnTarget );

        model.put( FormsConstants.MARK_ID_STEP, bStepValidated ? nIdStepTarget : _formDisplay.getStepId( ) );
        model.put( FormsConstants.MARK_LIST_GROUPS, listStepGroups );
        model.put( FormsConstants.MARK_LIST_AVAILABLE_POSITIONS, listAvailablePositionsInParentGroup );
        model.put( MARK_STEP_VALIDATED, bStepValidated );
        model.put( MARK_GROUP_VALIDATED, bGroupValidated );
        model.put( FormsConstants.MARK_DISPLAY_ORDER, nTargetPosition );
        model.put( FormsConstants.MARK_ID_STEP, bStepValidated ? nIdStepTarget : _formDisplay.getStepId( ) );
        model.put( FormsConstants.MARK_ID_PARENT, bGroupValidated ? nIdParentTarget : 0 );

        return model;
    }

    /**
     * Perform the group bean validation
     * 
     * @return The boolean which indicate if a group is valid
     */
    private boolean validateGroup( )
    {
        boolean bValidGroup = true;

        if ( _group.getIterationMax( ) != 0 && _group.getIterationMin( ) > _group.getIterationMax( ) )
        {
            bValidGroup = false;
            addError( ERROR_ITERATION_NUMBER, getLocale( ) );
        }

        if ( !validateBean( _group, GROUP_VALIDATION_ATTRIBUTES_PREFIX ) )
        {
            bValidGroup = false;
        }

        return bValidGroup;
    }

    /**
     * Returns the columns of a layout, labelled for the select or the radio buttons of the column
     *
     * @param nLayout
     *            the layout of the step or of the group
     * @return the columns, from 1 to the number of columns of the layout
     */
    private ReferenceList getColumnReferenceList( int nLayout )
    {
        ReferenceList listColumns = new ReferenceList( );
        for ( int nColumn = FormLayout.FIRST_COLUMN; nColumn <= FormLayout.getColumnCount( nLayout ); nColumn++ )
        {
            listColumns.addItem( nColumn, I18nService.getLocalizedString( PROPERTY_COLUMN_LABEL, getLocale( ) ) + " " + nColumn );
        }
        return listColumns;
    }

    /**
     * Puts in the model the columns of the step or group that holds a question or a group, and the column it is in, for the column choice of its
     * creation or modification screen. The screen shows the choice only when there are several columns.
     *
     * @param model
     *            the model
     * @param nIdStep
     *            the step
     * @param nIdParent
     *            the parent display, 0 for the root of the step
     * @param nColumn
     *            the column of the question or of the group, starting at 1
     */
    private void putColumnChoice( Models model, int nIdStep, int nIdParent, int nColumn )
    {
        int nLayout = getFormDisplayService( ).getContainerLayout( nIdStep, nIdParent );
        model.put( MARK_LIST_COLUMNS, getColumnReferenceList( nLayout ) );
        model.put( MARK_DISPLAY_COLUMN, FormLayout.normalizeColumn( nColumn, nLayout ) );
    }

    /**
     * Puts in the model the column choice of an existing question or group
     *
     * @param model
     *            the model
     * @param display
     *            the display of the question or of the group, may be null
     */
    private void putColumnChoice( Models model, FormDisplay display )
    {
        if ( display != null )
        {
            putColumnChoice( model, display.getStepId( ), display.getParentId( ), display.getDisplayColumn( ) );
        }
    }

    /**
     * Creates a question or a group with its display, then places the display in the column chosen on the creation screen, in one transaction under
     * the lock of the step: a refusal (step removed meanwhile) or an error rolls everything back
     *
     * @param request
     *            the request
     * @param nIdStep
     *            the step of the new display
     * @param creation
     *            creates the question or the group and returns its display to create, or null if it was not created
     * @return the display created, null if the creation was refused (the error is added) or did not happen
     */
    private FormDisplay createUnderStepLock( HttpServletRequest request, int nIdStep, FormBuilderService.LockedStepsWork<FormDisplay> creation )
    {
        try
        {
            // the position of the new display is the next one of its parent: computed under the lock of the step, so that a creation, a move or a
            // duplication of the same step running meanwhile never ends at the same position
            return _formBuilderService.runOnLockedSteps( ( ) -> {
                FormDisplay display = creation.run( );
                if ( display != null )
                {
                    getFormDatabaseService( ).createFormDisplay( display );
                    if ( display.getId( ) != INTEGER_MINUS_ONE )
                    {
                        applyColumnChoice( request, display );
                    }
                }
                return display;
            }, nIdStep );
        }
        catch( FormBuilderException e )
        {
            addError( e.getMessageKey( ), getLocale( ) );
            return null;
        }
    }

    /**
     * Carries a code already used out of a creation under the lock of the step, so that the creation is rolled back
     */
    private static final class CodeAlreadyExistsRuntimeException extends RuntimeException
    {
        private static final long serialVersionUID = 1L;

        CodeAlreadyExistsRuntimeException( CodeAlreadyExistsException cause )
        {
            super( cause );
        }
    }

    /**
     * Moves a question or a group to the end of the column chosen on its modification screen, in one transaction under the lock of its step
     *
     * @param request
     *            the request
     * @param display
     *            the display of the question or of the group, may be null
     */
    private void applyColumnChoiceUnderStepLock( HttpServletRequest request, FormDisplay display )
    {
        if ( display == null )
        {
            return;
        }
        try
        {
            _formBuilderService.runOnLockedSteps( ( ) -> {
                applyColumnChoice( request, display );
                return null;
            }, display.getStepId( ) );
        }
        catch( FormBuilderException e )
        {
            addError( e.getMessageKey( ), getLocale( ) );
        }
    }

    /**
     * Moves a question or a group to the end of the column chosen on its creation or modification screen, when that column is not the one it is in.
     * Nothing changes when the screen posted no column (its step or group has one column). To be run under the lock of the step of the display.
     *
     * @param request
     *            the request
     * @param display
     *            the display of the question or of the group, may be null
     */
    private void applyColumnChoice( HttpServletRequest request, FormDisplay display )
    {
        String strColumn = request.getParameter( PARAMETER_DISPLAY_COLUMN );
        if ( display == null || StringUtils.isBlank( strColumn ) )
        {
            return;
        }

        int nLayout = getFormDisplayService( ).getContainerLayout( display.getStepId( ), display.getParentId( ) );
        int nColumn = FormLayout.normalizeColumn( NumberUtils.toInt( strColumn, FormLayout.FIRST_COLUMN ), nLayout );
        if ( nColumn != FormLayout.normalizeColumn( display.getDisplayColumn( ), nLayout ) )
        {
            FormDisplay displayStored = FormDisplayHome.findByPrimaryKeyFromDatabase( display.getId( ) );
            _formBuilderService.moveDisplay( displayStored, displayStored.getStepId( ), displayStored.getParentId( ), nColumn, Integer.MAX_VALUE,
                    getFormDatabaseService( ), getFormDisplayService( ) );
        }
    }

    /**
     * Returns the display of a question or of a group of a form. The type is checked because a question and a group may share an identifier.
     *
     * @param nIdForm
     *            the form
     * @param nIdComposite
     *            the identifier of the question or of the group
     * @param type
     *            the type of the composite
     * @return the display, null if none
     */
    private FormDisplay findDisplayOfComposite( int nIdForm, int nIdComposite, CompositeDisplayType type )
    {
        return FormDisplayHome.getFormDisplayByForm( nIdForm ).stream( )
                .filter( display -> display.getCompositeId( ) == nIdComposite && type.getLabel( ).equalsIgnoreCase( display.getCompositeType( ) ) ).findFirst( )
                .orElse( null );
    }

    /**
     * Tell whether a position can receive the FormDisplay to move: the positions offered by the move screen, from 1 to the number of the other elements
     * of the target column, plus one
     * 
     * @param formDisplayToMove
     *            the FormDisplay to be moved
     * @param nIdStepTarget
     *            the target Step identifier
     * @param nIdParentTarget
     *            the target Parent Display identifier (0 if root level of the step )
     * @param nColumnTarget
     *            the target column of the parent, starting at 1
     * @param nDisplayOrderTarget
     *            the target position within the column
     * @return true if the position exists in the target group, false otherwise
     */
    protected boolean isValidDisplayOrderTarget( FormDisplay formDisplayToMove, int nIdStepTarget, int nIdParentTarget, int nColumnTarget,
            int nDisplayOrderTarget )
    {
        int nMaxDisplayOrder = getFormDisplayService( )
                .getListAvailablePositionsInColumn( nIdStepTarget, nIdParentTarget, nColumnTarget, formDisplayToMove, getLocale( ) ).size( );

        return ( nDisplayOrderTarget >= 1 ) && ( nDisplayOrderTarget <= nMaxDisplayOrder );
    }

    /**
     * Process the FormDisplay move: Update the idParent, idStep and depth of the display and all its descendants Rebuild the Position values of the Display and
     * all its sibling inside Parent If move to a different group, rebuild the positions sequence within the origin group
     * 
     * @param formDisplayToMove
     *            the FormDisplay to be moved
     * 
     * @param nIdStepTarget
     *            the target Step identifier
     * 
     * @param nIdParentTarget
     *            the target Parent Display identifier (0 if root level of the step )
     * 
     * @param nColumnTarget
     *            the target column of the parent, starting at 1
     *
     * @param nDisplayOrderTarget
     *            the target position within the column
     * @return true if the display was moved; false if another user moved or removed it meanwhile, an error being added
     */
    protected boolean moveDisplay( FormDisplay formDisplayToMove, int nIdStepTarget, int nIdParentTarget, int nColumnTarget, int nDisplayOrderTarget )
    {
        try
        {
            _formBuilderService.moveDisplayUnderLock( formDisplayToMove, nIdStepTarget, nIdParentTarget, nColumnTarget, nDisplayOrderTarget,
                    getFormDatabaseService( ), getFormDisplayService( ) );
            return true;
        }
        catch( FormBuilderException e )
        {
            addError( e.getMessageKey( ), getLocale( ) );
            return false;
        }
    }

    /**
     * Duplicates the question given by the request (parameter id_target) right after it, with its entry, its fields and its validation controls. The
     * conditional controls the question is the source of are not copied: they belong to the displays they condition. The work is done by
     * {@link FormBuilderService#duplicateQuestion(int, int, java.util.Locale)}, shared with the form builder.
     * 
     * @param request
     *            The HTTP request
     * @return true if the question was duplicated; false otherwise, an error message being added
     */
    protected boolean processQuestionDuplication( HttpServletRequest request )
    {
        int nIdQuestion = NumberUtils.toInt( request.getParameter( FormsConstants.PARAMETER_ID_TARGET ), INTEGER_MINUS_ONE );
        int nIdStep = NumberUtils.toInt( request.getParameter( FormsConstants.PARAMETER_ID_STEP ), INTEGER_MINUS_ONE );

        if ( ( _step == null ) || nIdStep != _step.getId( ) )
        {
            _step = getFormDatabaseService( ).findStepByPrimaryKey( nIdStep );
        }
        if ( _step == null )
        {
            addError( ERROR_QUESTION_NOT_CREATED, getLocale( ) );
            return false;
        }

        FormDisplay displayToCopy = getFormDatabaseService( ).getFormDisplayByFormStepAndComposite( _step.getIdForm( ), _step.getId( ), nIdQuestion );
        try
        {
            if ( displayToCopy == null )
            {
                throw new FormBuilderException( FormBuilderService.ERROR_DISPLAY_NOT_FOUND );
            }
            _formBuilderService.duplicateQuestion( _step.getIdForm( ), displayToCopy.getId( ), getLocale( ) );
            logAdminAction( AccessLoggerConstants.EVENT_TYPE_CREATE, "forms.copyQuestion", Map.of( "id_form", _step.getIdForm( ), "id_step", _step.getId( ), "id_question_source", nIdQuestion ) );
            return true;
        }
        catch( FormBuilderException e )
        {
            LOGGER.error( "Unable to duplicate the question {} : {}", nIdQuestion, e.getMessageKey( ) );
            addError( ERROR_QUESTION_NOT_CREATED, getLocale( ) );
            return false;
        }
    }

    /**
     * Check if the question code already exists or not
     * 
     * @param strCode
     *            The question code
     * @param nIdForm
     *            The id of the form
     * @return true if the code already exists; false otherwise
     */
    private boolean checkCodeAlreadyExists( String strCode, int nIdForm, int nIdEntry )
    {
        List<Question> listQuestionOfForm = getFormDatabaseService( ).getListQuestionByForm( nIdForm );

        for ( Question question : listQuestionOfForm )
        {
            if ( question.getCode( ).equals( strCode ) && nIdEntry != question.getIdEntry( ) )
            {
                return true;
            }
        }
        return false;
    }

    /**
     * Returns the question this session last created or opened, so that the form builder can place the question its creation screen just created
     *
     * @return the question identifier, 0 if none
     */
    public int getWorkingQuestionId( )
    {
        return _question != null ? _question.getId( ) : 0;
    }

    /**
     * Returns the group this session last created or opened, so that the form builder can place the group its creation screen just created
     *
     * @return the group identifier, 0 if none
     */
    public int getWorkingGroupId( )
    {
        return _group != null ? _group.getId( ) : 0;
    }

    protected IFormDisplayService getFormDisplayService( )
    {
        if ( _formDisplayService == null )
        {
            _formDisplayService = initFormDisplayService( );
        }
        return _formDisplayService;
    }

    protected abstract IFormDisplayService initFormDisplayService( );

    protected IFormDatabaseService getFormDatabaseService( )
    {
        if ( _formDatabaseService == null )
        {
            _formDatabaseService = initFormDatabaseService( );
        }
        return _formDatabaseService;
    }

    protected abstract IFormDatabaseService initFormDatabaseService( );
    
    /**
    * Checks if the given entry type service can use reference lists.
    * Reference lists are supported by entry types that allow users to select
    * from predefined options.
    *
    * @param entryTypeService
    *            the entry type service to check
    * @return true if the entry type can use reference lists, false otherwise
    */
   private boolean canUseReferenceList( IEntryTypeService entryTypeService )
   {
	   return ENTRY_TYPE_USER_REF_LIST.stream( )
		        .anyMatch( clazz -> clazz.isInstance( entryTypeService ) );
   }
}
