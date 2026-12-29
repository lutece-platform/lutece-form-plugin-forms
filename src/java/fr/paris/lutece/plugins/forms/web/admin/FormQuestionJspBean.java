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
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import jakarta.enterprise.context.SessionScoped;
import jakarta.inject.Inject;
import jakarta.inject.Named;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import fr.paris.lutece.portal.service.util.AppPathService;
import org.apache.commons.collections.CollectionUtils;
import org.apache.commons.lang3.BooleanUtils;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.math.NumberUtils;

import fr.paris.lutece.plugins.forms.business.CompositeDisplayType;
import fr.paris.lutece.plugins.forms.business.Control;
import fr.paris.lutece.plugins.forms.business.ControlHome;
import fr.paris.lutece.plugins.forms.business.ControlType;
import fr.paris.lutece.plugins.forms.business.Form;
import fr.paris.lutece.plugins.forms.business.FormDisplay;
import fr.paris.lutece.plugins.forms.business.FormDisplayHome;
import fr.paris.lutece.plugins.forms.business.FormHome;
import fr.paris.lutece.plugins.forms.business.FormLayout;
import fr.paris.lutece.plugins.forms.business.Group;
import fr.paris.lutece.plugins.forms.business.GroupHome;
import fr.paris.lutece.plugins.forms.business.Step;
import fr.paris.lutece.plugins.forms.business.StepHome;
import fr.paris.lutece.plugins.forms.service.FormBuilderException;
import fr.paris.lutece.plugins.forms.service.FormDatabaseService;
import fr.paris.lutece.plugins.forms.service.FormDisplayService;
import fr.paris.lutece.plugins.forms.service.FormService;
import fr.paris.lutece.plugins.forms.service.FormsResourceIdService;
import fr.paris.lutece.plugins.forms.service.IFormDatabaseService;
import fr.paris.lutece.plugins.forms.service.IFormDisplayService;
import fr.paris.lutece.plugins.forms.util.FormsConstants;
import fr.paris.lutece.plugins.forms.util.FormsEntryUtils;
import fr.paris.lutece.plugins.forms.web.ICompositeDisplay;
import fr.paris.lutece.plugins.forms.web.exception.CodeAlreadyExistsException;
import fr.paris.lutece.plugins.genericattributes.business.Entry;
import fr.paris.lutece.plugins.genericattributes.business.EntryHome;
import fr.paris.lutece.plugins.genericattributes.business.Field;
import fr.paris.lutece.plugins.genericattributes.business.FieldHome;
import fr.paris.lutece.plugins.genericattributes.service.entrytype.EntryTypeServiceManager;
import fr.paris.lutece.plugins.genericattributes.service.entrytype.IEntryTypeService;
import fr.paris.lutece.portal.service.admin.AccessDeniedException;
import fr.paris.lutece.portal.service.file.FileServiceException;
import fr.paris.lutece.portal.service.i18n.I18nService;
import fr.paris.lutece.portal.service.image.ImageResourceManager;
import fr.paris.lutece.portal.service.message.AdminMessage;
import fr.paris.lutece.portal.service.message.AdminMessageService;
import fr.paris.lutece.portal.service.security.SecurityTokenHandler;
import fr.paris.lutece.portal.service.template.AppTemplateService;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import fr.paris.lutece.portal.util.mvc.admin.annotations.Controller;
import fr.paris.lutece.portal.web.cdi.mvc.Models;
import fr.paris.lutece.portal.util.mvc.commons.annotations.Action;
import fr.paris.lutece.portal.util.mvc.commons.annotations.View;
import fr.paris.lutece.portal.util.mvc.utils.MVCUtils;
import fr.paris.lutece.portal.service.template.HtmlMarkup;
import fr.paris.lutece.util.ReferenceList;
import fr.paris.lutece.util.html.HtmlTemplate;
import fr.paris.lutece.util.url.UrlItem;

/**
 * This class provides the user interface to manage Form features ( manage, create, modify, remove )
 */
@SessionScoped
@Named
@Controller( controllerJsp = "ManageQuestions.jsp", controllerPath = "jsp/admin/plugins/forms/", right = "FORMS_MANAGEMENT", securityTokenEnabled=true )
public class FormQuestionJspBean extends AbstractFormQuestionJspBean
{
    private static final Logger LOGGER = LogManager.getLogger( );
    private static final long serialVersionUID = 7515975782241863390L;

    // Templates
    private static final String TEMPLATE_MANAGE_QUESTIONS = "/admin/plugins/forms/manage_questions.html";
    private static final String TEMPLATE_CREATE_GROUP = "/admin/plugins/forms/create_group.html";
    private static final String TEMPLATE_MODIFY_GROUP = "/admin/plugins/forms/modify_group.html";
    private static final String TEMPLATE_MOVE_COMPOSITE = "/admin/plugins/forms/move_composite.html";
    private static final String TEMPLATE_BREADCRUMBS = "/admin/plugins/forms/entries/all_entry_breadcrumbs.html";

    // Jsp
    private static final String JSP_MANAGE_QUESTIONS = "jsp/admin/plugins/forms/ManageQuestions.jsp";
    
    // Properties
    private static final String PROPERTY_CREATE_GROUP_TITLE = "forms.create_group.title";

    // Views
    private static final String VIEW_MANAGE_QUESTIONS = "manageQuestions";

    // Actions
    private static final String ACTION_REMOVE_FILE = "removeFileComment";
    
    // Messages
    private static final String MESSAGE_CANT_REMOVE_ENTRY_RESOURCES_ATTACHED = "forms.message.cantRemoveEntry.resourceAttached";
    private static final String MESSAGE_CANT_REMOVE_GROUP_RESOURCES_ATTACHED = "forms.message.cantRemoveGroup.resourceAttached";
    private static final String MESSAGE_CANT_REMOVE_ENTRY_CONDITION_ATTACHED = "forms.message.cantRemoveEntry.conditionAttached";
    private static final String MESSAGE_DEPENDENT_QUESTIONS_WARNING = "forms.modify_entry.dependentQuestionsWarning";

    // Warning messages
    private static final String WARNING_CONFIRM_REMOVE_QUESTION_FORM_ACTIVE = "forms.warning.deleteComposite.confirmRemoveQuestion.formActive";
    private static final String WARNING_CONFIRM_REMOVE_GROUP_ANY_QUESTIONS_FORM_ACTIVE = "forms.warning.deleteComposite.confirmRemoveGroup.formActive";
    private static final String WARNING_INSUFFICIENT_MODIFY_PERMISSION_TO_DELETE_COMPOSITE = "forms.warning.deleteComposite.insufficientModifyPermission";

    // Markers
    private static final String MARK_FIELDS_LIST_BY_ID_ENTRIES = "fields_list_by_id_entries";
    private static final String MARK_DEPENDENT_QUESTIONS_WARNING = "dependent_questions_warning";
    private static final String MARK_DISPLAY_COLUMNS = "display_columns";

    // Constants
    private static final String PUBLIC_IMAGE_RESOURCE = "public_image_resource";
    private static final String ILLUSTRATION_IMAGE = "illustration_image";
    
    // Other
    @Inject
    private FormService _formService;
    @Inject
    private SecurityTokenHandler _securityTokenHandler;
    @Inject
    private FormDatabaseService _formDatabaseService;
    @Inject
    private FormDisplayService _formDisplayService;
    private Form _form;

    /**
     * {@inheritDoc} The user must be allowed to modify every form referenced by the request, whatever the view or action
     */
    @Override
    public String processController( HttpServletRequest request, HttpServletResponse response ) throws AccessDeniedException
    {
        checkUserPermissionOnReferencedForms( request );

        return super.processController( request, response );
    }

    /**
     * Build the Manage View
     * 
     * @param request
     *            The HTTP request
     * @return The page
     */
    @View( value = VIEW_MANAGE_QUESTIONS, defaultView = true )
    public String getManageQuestions( HttpServletRequest request ) throws AccessDeniedException
    {
        Locale locale = getLocale( );

        int nIdStep = NumberUtils.toInt( request.getParameter( FormsConstants.PARAMETER_ID_STEP ), INTEGER_MINUS_ONE );

        _step = StepHome.findByPrimaryKey( nIdStep );
        if ( _step == null )
        {
            return redirectToViewManageForm( request );
        }
        _form = FormHome.findByPrimaryKey( _step.getIdForm( ) );
        checkWorkgroupPermission( _step.getIdForm( ), request );

        String strInfoKey = request.getParameter( FormsConstants.PARAMETER_INFO_KEY );
        if ( StringUtils.isNotEmpty( strInfoKey ) )
        {
            addInfo( strInfoKey, getLocale( ) );
        }

        Models model = getRequestModel( );
        model.put( FormsConstants.MARK_STEP, _step );
        model.put( FormsConstants.MARK_FORM, _form );

        List<ICompositeDisplay> listICompositeDisplay = _formService.getStepCompositeList( nIdStep );

        model.put( FormsConstants.MARK_COMPOSITE_LIST, listICompositeDisplay );
        model.put( MARK_DISPLAY_COLUMNS, getDisplayColumns( listICompositeDisplay ) );
        model.put( FormsConstants.MARK_ENTRY_TYPE_REF_LIST, FormsEntryUtils.initListEntryType( ) );
        model.put( FormsConstants.MARK_ID_PARENT, _nIdParentSelected );
        model.put( FormsConstants.MARK_PROD_URL, AppPathService.getProdUrl( request ) );
        putLinkTokens( request, model, ACTION_DUPLICATE_QUESTION );

        setPageTitleProperty( StringUtils.EMPTY );
        HtmlTemplate templateList = getTemplateWithPageToken( TEMPLATE_MANAGE_QUESTIONS, locale, request );

        return getAdminPage( templateList.getHtml( ) );
    }

    /**
     * Gets the entry creation page
     * 
     * @param request
     *            The HTTP request
     * @return The entry creation page
     */
    @View( VIEW_CREATE_QUESTION )
    public String getCreateQuestion( HttpServletRequest request ) throws AccessDeniedException
    {
        Models model = initCreateQuestionModel( request );
        if ( model == null )
        {
            return redirectToViewManageForm( request );
        }

        _form = FormHome.findByPrimaryKey( _step.getIdForm( ) );
        checkWorkgroupPermission( _step.getIdForm( ), request );
        model.put( FormsConstants.MARK_FORM, _form );
        model.put( MARK_ADD_FILE_COMMENT, true );
        model.put( MARK_ACTION, JSP_MANAGE_QUESTIONS );
        model.put( FormsConstants.MARK_BREADCRUMBS, HtmlMarkup.of( AppTemplateService.getTemplate( TEMPLATE_BREADCRUMBS, request.getLocale( ), model ).getHtml( ) ) );

        IEntryTypeService entryTypeService = EntryTypeServiceManager.getEntryTypeService( _entry );
        HtmlTemplate template = getTemplateWithPageToken( entryTypeService.getTemplateCreate( _entry, false ), getLocale( ), request );
        return getAdminPage( template.getHtml( ) );
    }

    /**
     * Gets the entry creation page
     * 
     * @param request
     *            The HTTP request
     * @return The entry creation page
     */
    @View( value = VIEW_CREATE_GROUP )
    public String getCreateGroup( HttpServletRequest request ) throws AccessDeniedException
    {

        Models model = initCreateGroupModel( request );
        if ( model == null )
        {
            return redirectToViewManageForm( request );
        }
        _form = FormHome.findByPrimaryKey( _step.getIdForm( ) );
        checkWorkgroupPermission( _step.getIdForm( ), request );
        model.put( FormsConstants.MARK_FORM, _form );

        setPageTitleProperty( PROPERTY_CREATE_GROUP_TITLE );
        HtmlTemplate template = getTemplateWithPageToken( TEMPLATE_CREATE_GROUP, getLocale( ), request );
        return getAdminPage( template.getHtml( ) );
    }

    /**
     * Perform the Group creation
     * 
     * @param request
     *            The HTTP request
     * @return The URL to go after performing the action
     */
    @Action( ACTION_CREATE_GROUP )
    public String doCreateGroup( HttpServletRequest request )
    {
        return createGroup( request, VIEW_MANAGE_QUESTIONS );
    }

    /**
     * Gets the entry creation page
     * 
     * @param request
     *            The HTTP request
     * @return The entry creation page
     */
    @View( value = VIEW_MODIFY_GROUP )
    public String getModifyGroup( HttpServletRequest request ) throws AccessDeniedException
    {
        Models model = initModifyGroupModel( request );
        if ( model == null )
        {
            return redirectToViewManageForm( request );
        }

        _form = FormHome.findByPrimaryKey( _step.getIdForm( ) );
        checkWorkgroupPermission( _step.getIdForm( ), request );
        model.put( FormsConstants.MARK_FORM, _form );

        setPageTitleProperty( PROPERTY_CREATE_GROUP_TITLE );
        HtmlTemplate template = getTemplateWithPageToken( TEMPLATE_MODIFY_GROUP, getLocale( ), request );
        return getAdminPage( template.getHtml( ) );
    }

    /**
     * Perform the Group creation
     * 
     * @param request
     *            The HTTP request
     * @return The URL to go after performing the action
     */
    @Action( ACTION_MODIFY_GROUP )
    public String doModifyGroup( HttpServletRequest request )
    {
        return modifyGroup( request, VIEW_MANAGE_QUESTIONS );
    }

    /**
     * Perform the Question creation with its Entry
     * 
     * @param request
     *            The HTTP request
     * @return The URL to go after performing the action
     */
    @Action( ACTION_CREATE_QUESTION )
    public String doCreateQuestion( HttpServletRequest request )
    {
        try
        {   	
            String strReturnUrl = processQuestionCreation( request, VIEW_MANAGE_QUESTIONS, getErrorReturnUrlOnCreation( request ) );

            if ( strReturnUrl != null )
            {
                return redirect( request, strReturnUrl );
            }
            else
            {
                addInfo( INFO_QUESTION_CREATED, getLocale( ) );
            }
        }
        catch( CodeAlreadyExistsException e )
        {
            LOGGER.debug( "{}{}", ERROR_CODE_EXISTS, e.getCode( ) );
            addError( ERROR_QUESTION_CODE_ALREADY_EXISTS, getLocale( ) );
        }
        return redirect( request, VIEW_MANAGE_QUESTIONS, FormsConstants.PARAMETER_ID_STEP, _step.getId( ) );

    }

    /**
     * Return the URL of the JSP manage questions of a step
     * 
     * @param request
     *            The HTTP request
     * @param nIdStep
     *            The step identifier
     * @return The URL of the JSP manage questions
     */
    private String getJspManageQuestions( HttpServletRequest request, int nIdStep )
    {
        UrlItem url = new UrlItem( AppPathService.getBaseUrl( request ) + JSP_MANAGE_QUESTIONS );
        url.addParameter( MVCUtils.PARAMETER_VIEW, VIEW_MANAGE_QUESTIONS );
        url.addParameter( FormsConstants.PARAMETER_ID_STEP, nIdStep );

        return url.getUrl( );
    }

    /**
     * Returns the URL to go to after displaying an error message on question creation
     * 
     * @param request
     *            The HTTP request
     * @return The URL to go to after displaying an error message
     */
    private String getErrorReturnUrlOnCreation( HttpServletRequest request )
    {
    	UrlItem errorReturnUrl = new UrlItem( JSP_MANAGE_QUESTIONS );
    	errorReturnUrl.addParameter( FormsConstants.PARAMETER_ID_STEP, NumberUtils.toInt( request.getParameter( FormsConstants.PARAMETER_ID_STEP ), INTEGER_MINUS_ONE ) );
    	errorReturnUrl.addParameter( FormsConstants.PARAMETER_BUTTON_TYPE_ENTRY, NumberUtils.toInt( request.getParameter( FormsConstants.PARAMETER_ID_ENTRY_TYPE ), INTEGER_MINUS_ONE ) );
    	errorReturnUrl.addParameter( FormsConstants.PARAMETER_ID_DISPLAY_PARENT, request.getParameter( FormsConstants.PARAMETER_ID_DISPLAY_PARENT ) );
    	
    	return errorReturnUrl.getUrl( );
    }
    
    /**
     * Perform the Question creation with its Entry and redirect to Entry fields management view
     * 
     * @param request
     *            The HTTP request
     * @return The URL to go after performing the action
     * @throws AccessDeniedException
     */
    @Action( value = ACTION_CREATE_QUESTION_AND_MANAGE_ENTRIES, securityTokenDisabled = true )
    public String doCreateQuestionAndManageEntries( HttpServletRequest request ) throws AccessDeniedException
    {
    	// CSRF Token control
        if ( !_securityTokenHandler.validate( request, ACTION_CREATE_QUESTION ) )
        {
            throw new AccessDeniedException( MESSAGE_ERROR_TOKEN );
        }
    	
        try
        {        	
            String strReturnUrl = processQuestionCreation( request, VIEW_MANAGE_QUESTIONS, getErrorReturnUrlOnCreation( request ) );
            return strReturnUrl != null ? redirect( request, strReturnUrl )
                    : redirect( request, VIEW_MODIFY_QUESTION, FormsConstants.PARAMETER_ID_STEP, _step.getId( ), FormsConstants.PARAMETER_ID_QUESTION,
                            _question.getId( ) );

        }
        catch( CodeAlreadyExistsException e )
        {
            LOGGER.debug( "{}{}", ERROR_CODE_EXISTS, e.getCode( ) );
            addError( ERROR_QUESTION_CODE_ALREADY_EXISTS, getLocale( ) );
            return redirect( request, VIEW_MANAGE_QUESTIONS, FormsConstants.PARAMETER_ID_STEP, _step.getId( ) );
        }
    }

    /**
     * Gets the Question entry modification page
     * 
     * @param request
     *            The HTTP request
     * @return The entry modification page
     */
    @View( value = VIEW_MODIFY_QUESTION )
    public String getModifyQuestion( HttpServletRequest request ) throws AccessDeniedException
    {
        Models model = initModifyQuestionModel( request );
        if ( model == null )
        {
            return redirectToViewManageForm( request );
        }
        Map<Integer, String> fieldsList = new HashMap<>( );

        if ( ( _form == null ) || ( _form.getId( ) != _entry.getIdResource( ) ) )
        {
            _form = FormHome.findByPrimaryKey( _entry.getIdResource( ) );
        }
        checkWorkgroupPermission( _entry.getIdResource( ), request );
        model.put( FormsConstants.MARK_FORM, _form );
        model.put( MARK_ADD_FILE_COMMENT, true );
        model.put( MARK_ACTION, JSP_MANAGE_QUESTIONS );
        model.put( FormsConstants.MARK_BREADCRUMBS, HtmlMarkup.of( AppTemplateService.getTemplate( TEMPLATE_BREADCRUMBS, request.getLocale( ), model ).getHtml( ) ) );
        putLinkTokens( request, model, ACTION_REMOVE_FILE );
        
        for( Field field : FieldHome.getFieldListByIdEntry( _question.getEntry().getIdEntry( ) ) )
        {
        	if( field.getCode( ).equals( ILLUSTRATION_IMAGE ) && field.getValue( ) != null )
        		fieldsList.put( field.getIdField( ), ImageResourceManager.getImageUrl( PUBLIC_IMAGE_RESOURCE, Integer.parseInt( field.getValue( ) ) )  );
        }
        
        model.put( MARK_FIELDS_LIST_BY_ID_ENTRIES, fieldsList );

        // The target of a conditional control is the display of the question (or group) which depends on this question
        long nDependentQuestions = ControlHome.getControlByQuestionAndType( _question.getId( ), ControlType.CONDITIONAL.getLabel( ) ).stream( )
                .map( Control::getIdControlTarget ).distinct( ).count( );
        if ( nDependentQuestions > 0 )
        {
            model.put( MARK_DEPENDENT_QUESTIONS_WARNING,
                    I18nService.getLocalizedString( MESSAGE_DEPENDENT_QUESTIONS_WARNING, new Object [ ] { nDependentQuestions }, getLocale( ) ) );
        }

        IEntryTypeService entryTypeService = EntryTypeServiceManager.getEntryTypeService( _entry );
        HtmlTemplate template = getTemplateWithPageToken( entryTypeService.getTemplateModify( _entry, false ), getLocale( ), request );
        return getAdminPage( template.getHtml( ) );
    }

    /**
     * Perform the Question update with its Entry
     * 
     * @param request
     *            The HTTP request
     * @return The URL to go after performing the action
     */
    @Action( ACTION_MODIFY_QUESTION )
    public String doModifyQuestion( HttpServletRequest request )
    {
        try
        {
            String strReturnUrl = processQuestionUpdate( request, getErrorReturnUrlOnModification( request ) );

            if ( strReturnUrl != null )
            {
                return redirect( request, strReturnUrl );
            }
            else
            {
                addInfo( INFO_QUESTION_UPDATED, getLocale( ) );
            }
        }
        catch( CodeAlreadyExistsException e )
        {
            LOGGER.debug( "{}{}", ERROR_CODE_EXISTS, e.getCode( ) );
            addError( ERROR_QUESTION_CODE_ALREADY_EXISTS, getLocale( ) );
        }
        return redirect( request, VIEW_MANAGE_QUESTIONS, FormsConstants.PARAMETER_ID_STEP, _step.getId( ) );

    }

    /**
     * Returns the URL to go to after displaying an error message on question modification
     * 
     * @param request
     *            The HTTP request
     * @return The URL to go to after displaying an error message
     */
    private String getErrorReturnUrlOnModification( HttpServletRequest request )
    {
    	UrlItem errorReturnUrl = new UrlItem( JSP_MANAGE_QUESTIONS );
    	errorReturnUrl.addParameter( FormsConstants.PARAMETER_TARGET_VIEW, VIEW_MODIFY_QUESTION );
    	errorReturnUrl.addParameter( FormsConstants.PARAMETER_ID_STEP, NumberUtils.toInt( request.getParameter( FormsConstants.PARAMETER_ID_STEP ), INTEGER_MINUS_ONE ) );
    	errorReturnUrl.addParameter( FormsConstants.PARAMETER_ID_QUESTION, NumberUtils.toInt( request.getParameter( FormsConstants.PARAMETER_ID_QUESTION ), INTEGER_MINUS_ONE ) );
    			
    	return errorReturnUrl.getUrl( );
    }
    
    /**
     * Perform the Question update with its Entry and redirect to the ModifyQuestion view
     * 
     * @param request
     *            The HTTP request
     * @return The URL to go after performing the action
     * @throws AccessDeniedException
     */
    @Action( value = ACTION_SAVE_QUESTION, securityTokenDisabled = true )
    public String doSaveQuestion( HttpServletRequest request ) throws AccessDeniedException
    {
    	if ( !_securityTokenHandler.validate( request, ACTION_MODIFY_QUESTION ) )
        {
            throw new AccessDeniedException( MESSAGE_ERROR_TOKEN );
        }

        try
        {
            String strReturnUrl = processQuestionUpdate( request, getErrorReturnUrlOnModification( request ) );

            if ( strReturnUrl != null )
            {
                return redirect( request, strReturnUrl );
            }
        }
        catch( CodeAlreadyExistsException e )
        {
            LOGGER.debug( "{}{}", ERROR_CODE_EXISTS, e.getCode( ) );
            addError( ERROR_QUESTION_CODE_ALREADY_EXISTS, getLocale( ) );
        }
        return redirect( request, VIEW_MODIFY_QUESTION, FormsConstants.PARAMETER_ID_STEP, _step.getId( ), FormsConstants.PARAMETER_ID_QUESTION,
                _question.getId( ) );
    }

    /**
     * Action for duplicate a question of the form
     * 
     * @param request
     *            The HttpServletRequest the request
     * @return the manage questions page
     */
    @Action( value = ACTION_DUPLICATE_QUESTION )
    public String doDuplicateQuestion( HttpServletRequest request )
    {
        if ( processQuestionDuplication( request ) )
        {
            addInfo( INFO_QUESTION_DUPLICATED, getLocale( ) );
        }
        if ( _step == null )
        {
            return redirectToViewManageForm( request );
        }
        return redirect( request, VIEW_MANAGE_QUESTIONS, FormsConstants.PARAMETER_ID_STEP, _step.getId( ) );
    }

    @Action( value = ACTION_REMOVE_FILE )
    public String doRemoveFileComment( HttpServletRequest request )
    {
        int id = NumberUtils.toInt( request.getParameter( FormsConstants.PARAMETER_ID_ENTRY ), INTEGER_MINUS_ONE );

        Entry entry = EntryHome.findByPrimaryKey( id );
        if ( entry == null || _step == null || _question == null )
        {
            return redirectToViewManageForm( request );
        }
        Field oldFile = entry.getFieldByCode( IEntryTypeService.FIELD_DOWNLOADABLE_FILE );
        if ( oldFile != null )
        {
            try {
				// a copy of the question shares the file: it is removed with its last question only
				if ( FieldHome.countByCodeAndValue( IEntryTypeService.FIELD_DOWNLOADABLE_FILE, oldFile.getValue( ) ) <= 1 )
				{
					_fileStoreProvider.delete( oldFile.getValue( ) );
				}
				FieldHome.remove( oldFile.getIdField( ) );
			} catch (FileServiceException e) {
				LOGGER.error( "The former file of a question could not be deleted", e );
			}
        }

        Map<String, String> additionalParameters = new HashMap<>( );
        additionalParameters.put( FormsConstants.PARAMETER_ID_STEP, String.valueOf( _step.getId( ) ) );
        additionalParameters.put( FormsConstants.PARAMETER_ID_QUESTION, String.valueOf( _question.getId( ) ) );
        return redirect( request, VIEW_MODIFY_QUESTION, additionalParameters );
    }

    /**
     * Gets the confirmation page of question/group deletion
     * 
     * @param request
     *            The HTTP request
     * @return the confirmation page of delete entry
     */
    @View( value = VIEW_CONFIRM_REMOVE_COMPOSITE, securityTokenAction = ACTION_REMOVE_COMPOSITE )
    public String getConfirmRemoveComposite( HttpServletRequest request )
    {
        int nIdStep = NumberUtils.toInt( request.getParameter( FormsConstants.PARAMETER_ID_STEP ), INTEGER_MINUS_ONE );
        int nIdDisplay = NumberUtils.toInt( request.getParameter( FormsConstants.PARAMETER_ID_DISPLAY ), INTEGER_MINUS_ONE );

        if ( nIdStep == INTEGER_MINUS_ONE || nIdDisplay == INTEGER_MINUS_ONE )
        {
            redirectToViewManageForm( request );
        }

        if ( ( _step == null ) || ( _step.getId( ) != nIdStep ) )
        {
            _step = StepHome.findByPrimaryKey( nIdStep );
        }

        int nIdForm = _step.getIdForm( );

        if ( nIdForm == INTEGER_MINUS_ONE )
        {
            redirectToViewManageForm( request );
        }

        if ( ( _form == null ) || _form.getId( ) != _step.getIdForm( ) )
        {
            _form = FormHome.findByPrimaryKey( _step.getIdForm( ) );
        }

        if ( _formDisplay == null || _formDisplay.getId( ) != nIdDisplay )
        {
            _formDisplay = FormDisplayHome.findByPrimaryKey( nIdDisplay );
        }

        try
        {
            checkUserPermission( Form.RESOURCE_TYPE, String.valueOf( _form.getId( ) ), FormsResourceIdService.PERMISSION_MODIFY, request, null );
        }
        catch ( AccessDeniedException e )
        {
            return redirect( request,
                    AdminMessageService.getMessageUrlReturningTo( request, WARNING_INSUFFICIENT_MODIFY_PERMISSION_TO_DELETE_COMPOSITE, AdminMessage.TYPE_STOP,
                            getJspManageQuestions( request, _formDisplay.getStepId( ) ) ) );
        }

        if ( _formService.existCompositeResponses( _formDisplay ) )
        {
            boolean bIsQuestion = CompositeDisplayType.QUESTION.getLabel( ).equalsIgnoreCase( _formDisplay.getCompositeType( ) );
            String strMessage = bIsQuestion ? MESSAGE_CANT_REMOVE_ENTRY_RESOURCES_ATTACHED : MESSAGE_CANT_REMOVE_GROUP_RESOURCES_ATTACHED;
            
            return redirect( request, AdminMessageService.getMessageUrlReturningTo( request, strMessage, AdminMessage.TYPE_STOP,
                    getJspManageQuestions( request, _formDisplay.getStepId( ) ) ) );
        }
        else if ( existsConditionUsingQuestion( _formDisplay ) )
        {
            return redirect( request, AdminMessageService.getMessageUrlReturningTo( request, MESSAGE_CANT_REMOVE_ENTRY_CONDITION_ATTACHED, AdminMessage.TYPE_STOP,
                    getJspManageQuestions( request, _formDisplay.getStepId( ) ) ) );
        }

        String strMessage = getConfirmMessageRemoveQuestion( _form, _formDisplay );
        UrlItem url = new UrlItem( getActionUrl( ACTION_REMOVE_COMPOSITE ) );
        url.addParameter( FormsConstants.PARAMETER_ID_DISPLAY, nIdDisplay );

        String strMessageUrl = AdminMessageService.getMessageUrl( request, strMessage,
                new Object[ ] { getFormDisplayService( ).getDisplayTitle( _formDisplay ) }, url.getUrl( ),
                AdminMessage.TYPE_CONFIRMATION );

        return redirect( request, strMessageUrl );
    }

    private String getConfirmMessageRemoveQuestion( Form form, FormDisplay formDisplay )
    {
        String strMessage = StringUtils.EMPTY;
        if ( CompositeDisplayType.QUESTION.getLabel( ).equalsIgnoreCase( formDisplay.getCompositeType( ) ) )
        {
            if ( form.isActive( ) )
            {
                strMessage = WARNING_CONFIRM_REMOVE_QUESTION_FORM_ACTIVE;
            }
            else
            {
                strMessage = WARNING_CONFIRM_REMOVE_QUESTION;
            }
        }
        else
            if ( CompositeDisplayType.GROUP.getLabel( ).equalsIgnoreCase( formDisplay.getCompositeType( ) ) )
            {
                if ( form.isActive( ) )
                {
                    strMessage = WARNING_CONFIRM_REMOVE_GROUP_ANY_QUESTIONS_FORM_ACTIVE;
                }
                else
                {
                    strMessage = WARNING_CONFIRM_REMOVE_GROUP_ANY_QUESTIONS;
                }

            }
        return strMessage;
    }
    
    /**
     * check that a condition (conditional display or transition) uses the question of the display, or a question of its descendants
     * 
     * @param formDisplay
     *            The form dispay
     * @return true if a conditional or transition control uses one of these questions, false otherwise
     */
    private boolean existsConditionUsingQuestion( FormDisplay formDisplay )
    {
        if ( CompositeDisplayType.QUESTION.getLabel( ).equalsIgnoreCase( formDisplay.getCompositeType( ) ) )
        {
            int nIdQuestion = formDisplay.getCompositeId( );
            return CollectionUtils.isNotEmpty( ControlHome.getControlByQuestionAndType( nIdQuestion, ControlType.CONDITIONAL.getLabel( ) ) )
                    || CollectionUtils.isNotEmpty( ControlHome.getControlByQuestionAndType( nIdQuestion, ControlType.TRANSITION.getLabel( ) ) );
        }

        for ( FormDisplay childDisplay : FormDisplayHome.getFormDisplayListByParent( formDisplay.getStepId( ), formDisplay.getId( ) ) )
        {
            if ( existsConditionUsingQuestion( childDisplay ) )
            {
                return true;
            }
        }

        return false;
    }

    /**
     * Perform the question suppression
     * 
     * @param request
     *            The HTTP request
     * @return The URL to go after performing the action
     */
    @Action( ACTION_REMOVE_COMPOSITE )
    public String doRemoveComposite( HttpServletRequest request ) throws AccessDeniedException
    {
        int nIdDisplay = NumberUtils.toInt( request.getParameter( FormsConstants.PARAMETER_ID_DISPLAY ), -1 );
        if ( _formDisplay == null || _formDisplay.getId( ) != nIdDisplay )
        {
            _formDisplay = FormDisplayHome.findByPrimaryKey( nIdDisplay );
        }

        if ( _formDisplay == null )
        {
            return redirectToViewManageForm( request );
        }

        checkUserPermission( Form.RESOURCE_TYPE, String.valueOf( _formDisplay.getFormId( ) ), FormsResourceIdService.PERMISSION_MODIFY,
                request, null );

        if ( existsConditionUsingQuestion( _formDisplay ) )
        {
            return redirect( request, AdminMessageService.getMessageUrlReturningTo( request, MESSAGE_CANT_REMOVE_ENTRY_CONDITION_ATTACHED, AdminMessage.TYPE_STOP,
                    getJspManageQuestions( request, _formDisplay.getStepId( ) ) ) );
        }

        try
        {
            FormDisplay displayToRemove = _formDisplay;
            // the siblings are renumbered under the lock of the step, from the database: a change of the same step running meanwhile is not lost
            _formBuilderService.runOnLockedSteps( ( ) -> {
                getFormDisplayService( ).deleteDisplayAndDescendants( nIdDisplay );
                getFormDisplayService( ).rebuildDisplayPositionSequence(
                        getFormDatabaseService( ).getFormDisplayListByParent( displayToRemove.getStepId( ), displayToRemove.getParentId( ) ) );
                return null;
            }, displayToRemove.getStepId( ) );
        }
        catch( FormBuilderException e )
        {
            addError( e.getMessageKey( ), getLocale( ) );
            return redirect( request, VIEW_MANAGE_QUESTIONS, FormsConstants.PARAMETER_ID_STEP, _formDisplay.getStepId( ) );
        }
        logAdminAction( AccessLoggerConstants.EVENT_TYPE_DELETE, "forms.removeComposite", Map.of( "id_form", _formDisplay.getFormId( ), "id_step", _formDisplay.getStepId( ), "id_display", nIdDisplay, "type", String.valueOf( _formDisplay.getCompositeType( ) ), "id_composite", _formDisplay.getCompositeId( ) ) );
        addInfo( INFO_DELETE_COMPOSITE_SUCCESSFUL, getLocale( ) );
        return redirect( request, VIEW_MANAGE_QUESTIONS, FormsConstants.PARAMETER_ID_STEP, _formDisplay.getStepId( ) );
    }

    /**
     * Returns the column of each question or group placed in a step or a group of several columns
     *
     * @param listCompositeDisplay
     *            the questions and groups of the step
     * @return the column, starting at 1, keyed by display identifier; a display whose step or group has one column is not listed
     */
    private Map<String, Integer> getDisplayColumns( List<ICompositeDisplay> listCompositeDisplay )
    {
        Map<Integer, Integer> mapLayoutByDisplay = new HashMap<>( );
        mapLayoutByDisplay.put( 0, FormLayout.normalize( _step.getLayout( ) ) );
        for ( ICompositeDisplay composite : listCompositeDisplay )
        {
            FormDisplay display = composite.getFormDisplay( );
            if ( display != null && CompositeDisplayType.GROUP.getLabel( ).equalsIgnoreCase( display.getCompositeType( ) ) )
            {
                Group group = GroupHome.findByPrimaryKey( display.getCompositeId( ) );
                mapLayoutByDisplay.put( display.getId( ), ( group != null ) ? FormLayout.normalize( group.getLayout( ) ) : FormLayout.ONE_COLUMN );
            }
        }

        Map<String, Integer> mapColumns = new HashMap<>( );
        for ( ICompositeDisplay composite : listCompositeDisplay )
        {
            FormDisplay display = composite.getFormDisplay( );
            int nLayout = ( display != null ) ? mapLayoutByDisplay.getOrDefault( display.getParentId( ), FormLayout.ONE_COLUMN ) : FormLayout.ONE_COLUMN;
            if ( FormLayout.getColumnCount( nLayout ) > 1 )
            {
                mapColumns.put( String.valueOf( display.getId( ) ), FormLayout.normalizeColumn( display.getDisplayColumn( ), nLayout ) );
            }
        }
        return mapColumns;
    }

    /**
     * Gets the Move component page
     * 
     * @param request
     *            The HTTP request
     * @return The move component page
     */
    @View( value = VIEW_MOVE_COMPOSITE )
    public String getMoveComposite( HttpServletRequest request )
    {
        Models model = initMoveCompositeModel( request );
        if ( model == null )
        {
            return redirectToViewManageForm( request );
        }

        Step stepTarget = StepHome.findByPrimaryKey( (int) model.get( FormsConstants.MARK_ID_STEP ) );
        ReferenceList listFormSteps = StepHome.getStepReferenceListByForm( stepTarget.getIdForm( ) );
        model.put( FormsConstants.MARK_LIST_STEPS, listFormSteps );

        HtmlTemplate template = getTemplateWithPageToken( TEMPLATE_MOVE_COMPOSITE, getLocale( ), request );
        return getAdminPage( template.getHtml( ) );
    }

    /**
     * Process the FormDisplay moving action
     * 
     * @param request
     *            The HTTP request
     * @return The move component page
     */
    @Action( ACTION_MOVE_COMPOSITE )
    public String doMoveComposite( HttpServletRequest request )
    {

        boolean bStepValidated = false;
        boolean bGroupValidated = false;

        int nIdDisplay = NumberUtils.toInt( request.getParameter( FormsConstants.PARAMETER_ID_DISPLAY ), -1 );

        if ( nIdDisplay == INTEGER_MINUS_ONE )
        {
            redirectToViewManageForm( request );
        }

        if ( _formDisplay == null || _formDisplay.getId( ) != nIdDisplay )
        {
            _formDisplay = FormDisplayHome.findByPrimaryKey( nIdDisplay );
        }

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

        int nIdStepTarget = NumberUtils.toInt( request.getParameter( FormsConstants.PARAMETER_ID_STEP ), INTEGER_MINUS_ONE );
        int nIdParentTarget = NumberUtils.toInt( request.getParameter( FormsConstants.PARAMETER_ID_PARENT ), INTEGER_MINUS_ONE );
        int nDisplayOrderTarget = NumberUtils.toInt( request.getParameter( FormsConstants.PARAMETER_DISPLAY_ORDER ), INTEGER_MINUS_ONE );
        int nColumnTarget = NumberUtils.toInt( request.getParameter( PARAMETER_DISPLAY_COLUMN ), FormLayout.FIRST_COLUMN );

        if ( ( nIdStepTarget == INTEGER_MINUS_ONE ) || ( nIdParentTarget == INTEGER_MINUS_ONE ) )
        {
            addError( ERROR_OCCURED_MOVING_COMPOSITE, getLocale( ) );
            return redirect( request, VIEW_MANAGE_QUESTIONS, FormsConstants.PARAMETER_ID_STEP, _formDisplay.getStepId( ) );
        }

        if ( nIdStepTarget != _nIdStepTarget )
        {
            bStepValidated = false;
        }

        if ( nIdParentTarget != _nIdParentTarget )
        {
            bGroupValidated = false;
        }

        if ( !( bStepValidated && bGroupValidated ) )
        {
            addError( ERROR_STEP_OR_GROUP_NOT_VALIDATED, getLocale( ) );
            return redirect( request, VIEW_MOVE_COMPOSITE, FormsConstants.PARAMETER_ID_DISPLAY, nIdDisplay );
        }

        if ( !isValidDisplayOrderTarget( _formDisplay, nIdStepTarget, nIdParentTarget, nColumnTarget, nDisplayOrderTarget ) )
        {
            addError( ERROR_DISPLAY_ORDER_NOT_VALID, getLocale( ) );
            return redirect( request, VIEW_MOVE_COMPOSITE, FormsConstants.PARAMETER_ID_DISPLAY, nIdDisplay );
        }

        if ( !moveDisplay( _formDisplay, nIdStepTarget, nIdParentTarget, nColumnTarget, nDisplayOrderTarget ) )
        {
            return redirect( request, VIEW_MANAGE_QUESTIONS, FormsConstants.PARAMETER_ID_STEP, _formDisplay.getStepId( ) );
        }

        logAdminAction( AccessLoggerConstants.EVENT_TYPE_MODIFY, "forms.moveComposite", Map.of( "id_form", _formDisplay.getFormId( ), "id_step", nIdStepTarget, "id_display", nIdDisplay, "type", String.valueOf( _formDisplay.getCompositeType( ) ), "id_composite", _formDisplay.getCompositeId( ) ) );
        addInfo( INFO_MOVE_COMPOSITE_SUCCESSFUL, getLocale( ) );

        return redirect( request, VIEW_MANAGE_QUESTIONS, FormsConstants.PARAMETER_ID_STEP, nIdStepTarget );
    }

    @Override
    protected IFormDatabaseService initFormDatabaseService( )
    {
        return _formDatabaseService;
    }

    @Override
    protected IFormDisplayService initFormDisplayService( )
    {
        return _formDisplayService;
    }
}
