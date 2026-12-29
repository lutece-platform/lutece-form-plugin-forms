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

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import fr.paris.lutece.portal.util.mvc.utils.MVCUtils;
import jakarta.enterprise.context.SessionScoped;
import jakarta.enterprise.inject.Instance;
import jakarta.inject.Inject;
import jakarta.inject.Named;
import jakarta.servlet.http.HttpServletRequest;

import fr.paris.lutece.plugins.forms.service.json.ImportReport;
import fr.paris.lutece.plugins.forms.business.StepHome;
import fr.paris.lutece.util.ReferenceItem;
import jakarta.servlet.http.HttpServletResponse;
import org.apache.commons.lang3.math.NumberUtils;

import com.fasterxml.jackson.core.JsonProcessingException;

import fr.paris.lutece.api.user.User;
import fr.paris.lutece.plugins.asynchronousupload.service.IAsyncUploadHandler;
import fr.paris.lutece.plugins.forms.business.Form;
import fr.paris.lutece.plugins.forms.business.FormAction;
import fr.paris.lutece.plugins.forms.business.FormActionHome;
import fr.paris.lutece.plugins.forms.business.FormHome;
import fr.paris.lutece.plugins.forms.business.FormMessage;
import fr.paris.lutece.plugins.forms.business.FormMessageHome;
import fr.paris.lutece.plugins.forms.business.FormResponse;
import fr.paris.lutece.plugins.forms.business.Question;
import fr.paris.lutece.plugins.forms.business.QuestionHome;
import fr.paris.lutece.plugins.forms.exception.FormJsonImportException;
import fr.paris.lutece.plugins.forms.service.FormCategoryService;
import fr.paris.lutece.plugins.forms.service.FormService;
import fr.paris.lutece.plugins.forms.service.IFormCreationActionProvider;
import fr.paris.lutece.plugins.forms.service.FormsResourceIdService;
import fr.paris.lutece.plugins.forms.service.json.FormJsonService;
import fr.paris.lutece.plugins.forms.util.FormsConstants;
import fr.paris.lutece.plugins.forms.util.FormsUtils;
import fr.paris.lutece.plugins.forms.web.breadcrumb.BreadcrumbManager;
import fr.paris.lutece.plugins.genericattributes.business.Entry;
import fr.paris.lutece.plugins.genericattributes.business.GenAttFileItem;
import fr.paris.lutece.plugins.genericattributes.service.entrytype.IEntryTypeService;
import fr.paris.lutece.portal.business.file.File;
import fr.paris.lutece.portal.business.file.FileHome;
import fr.paris.lutece.portal.business.physicalfile.PhysicalFile;
import fr.paris.lutece.portal.business.physicalfile.PhysicalFileHome;
import fr.paris.lutece.portal.business.rbac.RBAC;
import fr.paris.lutece.portal.business.user.AdminUser;
import fr.paris.lutece.portal.service.accesscontrol.AccessControlService;
import fr.paris.lutece.portal.service.admin.AccessDeniedException;
import fr.paris.lutece.portal.service.captcha.ICaptchaService;
import fr.paris.lutece.portal.service.i18n.I18nService;
import fr.paris.lutece.portal.service.message.AdminMessage;
import fr.paris.lutece.portal.service.message.AdminMessageService;
import fr.paris.lutece.portal.service.plugin.Plugin;
import fr.paris.lutece.portal.service.plugin.PluginService;
import fr.paris.lutece.portal.service.rbac.RBACService;
import fr.paris.lutece.portal.service.security.AccessLoggerConstants;
import fr.paris.lutece.portal.service.security.SecurityTokenService;
import fr.paris.lutece.portal.service.template.AppTemplateService;
import fr.paris.lutece.portal.service.upload.MultipartItem;
import fr.paris.lutece.portal.service.util.AppException;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import fr.paris.lutece.portal.service.util.AppPathService;
import fr.paris.lutece.portal.service.util.AppPropertiesService;
import fr.paris.lutece.portal.service.util.BeanUtils;
import fr.paris.lutece.portal.service.workflow.WorkflowService;
import fr.paris.lutece.portal.service.workgroup.AdminWorkgroupService;
import fr.paris.lutece.portal.util.mvc.admin.annotations.Controller;
import fr.paris.lutece.portal.web.cdi.mvc.Models;
import fr.paris.lutece.portal.util.mvc.commons.annotations.Action;
import fr.paris.lutece.portal.util.mvc.commons.annotations.View;
import fr.paris.lutece.portal.web.LocalVariables;
import fr.paris.lutece.portal.web.resource.ExtendableResourcePluginActionManager;
import fr.paris.lutece.portal.web.upload.MultipartHttpServletRequest;
import fr.paris.lutece.portal.web.util.LocalizedPaginator;
import fr.paris.lutece.util.ReferenceList;
import fr.paris.lutece.util.file.FileUtil;
import fr.paris.lutece.util.filesystem.FileSystemUtil;
import fr.paris.lutece.util.html.AbstractPaginator;
import fr.paris.lutece.util.html.HtmlTemplate;
import fr.paris.lutece.util.url.UrlItem;

/**
 * This class provides the user interface to manage Form features ( manage, create, modify, remove )
 */
@SessionScoped
@Named
@Controller( controllerJsp = "ManageForms.jsp", controllerPath = "jsp/admin/plugins/forms/", right = "FORMS_MANAGEMENT", securityTokenEnabled=true )
public class FormJspBean extends AbstractJspBean
{
    private static final Logger LOGGER = LogManager.getLogger( );
    // Rights
    public static final String RIGHT_FORMS_MANAGEMENT = "FORMS_MANAGEMENT";

    private static final long serialVersionUID = 7515975782241863390L;

    private static final String EMPTY_STRING = "";

    // Templates
    private static final String TEMPLATE_MANAGE_FORMS = "/admin/plugins/forms/manage_forms.html";
    // the fields of a form and of its end message the creation and modification screens edit: never an identifier nor the logo (its file is
    // read from the upload)
    private static final Set<String> FORM_EDITABLE_FIELDS = Set.of( "title", "description", "availabilityStartDate", "availabilityEndDate",
            "workgroup", "idWorkflow", "authentificationNeeded", "breadcrumbName", "returnUrl", "displaySummary", "maxNumberResponse",
            "oneResponseByUser", "captchaStepInitial", "captchaStepFinal", "captchaRecap", "countResponses", "labelFinalButton", "unavailableMessage",
            "idCategory", "backupEnabled", "backupStoragePeriod", "accessToResponsesByRole" );
    private static final Set<String> FORM_MESSAGE_EDITABLE_FIELDS = Set.of( "endMessageDisplay", "endMessage", "labelEndMessageButton" );
    private static final String TEMPLATE_CREATE_FORM = "/admin/plugins/forms/create_form.html";
    private static final String TEMPLATE_MODIFY_FORM = "/admin/plugins/forms/modify_form.html";
    private static final String TEMPLATE_MODIFY_FORM_PUBLICATION = "/admin/plugins/forms/modify_publication.html";
    private static final String TEMPLATE_MANAGE_QUESTION_PUBLICATION = "/admin/plugins/forms/manage_forms_questions_publication.html";

    private static final String PARAMETER_PAGE_INDEX = "page_index";
    private static final String PARAMETER_JSON_FILE = "json_file";
    private static final String PARAMETER_LOGO = "upload_logo";
    private static final String PARAMETER_ID_ACCESS_CONTROL = "id_accesscontrol";

    // Properties for page titles
    private static final String PROPERTY_PAGE_TITLE_MODIFY_FORM = "forms.modify_form.pageTitle";
    private static final String PROPERTY_PAGE_TITLE_CREATE_FORM = "forms.create_form.pageTitle";

    // Markers
    private static final String MARK_FORM_LIST = "form_list";
    private static final String MARK_PAGINATOR = "paginator";
    private static final String MARK_NB_ITEMS_PER_PAGE = "nb_items_per_page";
    private static final String MARK_LOCALE = "locale";
    private static final String MARK_FORM = "form";
    private static final String MARK_FORM_MESSAGE = "formMessage";
    private static final String MARK_BREADCRUMB_TYPE = "breadcrumbTypes";
    private static final String MARK_PERMISSION_CREATE_FORMS = "permission_create_forms";
    private static final String MARK_FORM_CREATION_ACTIONS = "form_creation_actions";
    private static final String MARK_WORKFLOW_REF_LIST = "workflow_list";
    private static final String MARK_WORKGROUP_REF_LIST = "workgroup_list";
    private static final String MARK_WEBAPP_URL = "webapp_url";
    private static final String MARK_IS_ACTIVE_KIBANA_FORMS_PLUGIN = "is_active_kibana_forms_plugin";
    private static final String MARK_IS_ACTIVE_CAPTCHA = "is_active_captcha";
    private static final String MARK_UPLOAD_HANDLER = "uploadHandler";
    private static final String MARK_ACCESSCONTROL_REF_LIST = "accesscontrol_list";
    private static final String MARK_ACCESSCONTROL_ID = "accesscontrol_id";
    private static final String MARK_QUESTIONLIST = "questionList";
    private static final String MARK_FORM_CATEGORY_LIST = "categoryList";
    private static final String MARK_FORMS_WITH_FINAL_STEP = "formsWithFinalStep";
    private static final String MARK_FORM_HAS_FINAL_STEP = "hasFinalStep";

    // Properties
    private static final String PROPERTY_ITEM_PER_PAGE = "forms.itemsPerPage";

    // Messages
    private static final String MESSAGE_CONFIRM_REMOVE_FORM = "forms.message.confirmRemoveForm";
    private static final String MESSAGE_CONFIRM_REMOVE_ACTIVE_FORM = "forms.message.confirmRemoveActiveForm";

    // Validations
    private static final String VALIDATION_ATTRIBUTES_PREFIX = "forms.model.entity.form.attribute.";

    // Views
    private static final String VIEW_MANAGE_FORMS = "manageForms";
    private static final String VIEW_CREATE_FORM = "createForm";
    private static final String VIEW_MODIFY_FORM = "modifyForm";
    private static final String VIEW_MODIFY_PUBLICATION = "modifyPublication";
    private static final String VIEW_CONFIRM_REMOVE_FORM = "confirmRemoveForm";
    private static final String VIEW_MANAGE_QUESTION_PUBLICATION = "manageQuestionPublication";

    // Actions
    public static final String ACTION_CREATE_FORM = "createForm";
    public static final String ACTION_MODIFY_FORM = "modifyForm";
    private static final String ACTION_MODIFY_PUBLICATION = "modifyFormPublication";
    private static final String ACTION_REMOVE_FORM = "removeForm";
    private static final String ACTION_DUPLICATE_FORM = "duplicateForm";
    private static final String ACTION_EXPORT_FORM = "doExportJson";
    private static final String ACTION_IMPORT_FORM = "doImportJson";
    private static final String ACTION_MODIFY_FORM_QUESTIONS_PUBLICATION = "modifyFormQuestions";

    // Infos
    private static final String INFO_FORM_CREATED = "forms.info.form.created";
    private static final String INFO_FORM_UPDATED = "forms.info.form.updated";
    private static final String INFO_FORM_REMOVED = "forms.info.form.removed";
    private static final String INFO_FORM_COPIED = "forms.info.form.copied";
    private static final String ERROR_FORM_NOT_COPIED = "forms.error.form.not.copied";
    private static final String ERROR_FORM_NOT_IMPORTED = "forms.error.form.not.imported";
    private static final String ERROR_FORM_IMPORT_FAILED = "forms.error.form.import.failed";

    // Errors
    private static final String ERROR_FORM_NOT_UPDATED = "forms.error.form.notUpdated";
    private static final String ERROR_FORM_DATE_START_AFTER_END = "forms.error.form.date.startAfterEnd";

    // Plugin names
    private static final String KIBANA_FORMS_PLUGIN_NAME = "kibana-forms";

    // Session variable to store working values
    private Form _form;
    private FormMessage _formMessage;

    private final int _nDefaultItemsPerPage = AppPropertiesService.getPropertyInt( PROPERTY_ITEM_PER_PAGE, 50 );
    private String _strCurrentPageIndex;
    private int _nItemsPerPage;

    // Other
    @Inject
    private FormService _formService;
    @Inject
    private FormCategoryService _formCategoryService;
    @Inject
    private WorkflowService _workflowService;
    @Inject
    private AccessControlService _accessControlService;
    @Inject
    @Named( "asynchronous-upload.asynchronousUploadHandler" )
    private IAsyncUploadHandler _uploadHandler;
    @Inject
    private SecurityTokenService _securityTokenService;
    @Inject
    @Named(BeanUtils.BEAN_CAPTCHA_SERVICE)
    private Instance<ICaptchaService> _captchaService;
    @Inject
    private FormJsonService _formJsonService;
    @Inject
    private Instance<IFormCreationActionProvider> _formCreationActionProviders;

    /**
     * Build the Manage View
     * 
     * @param request
     *            The HTTP request
     * @return The page
     */
    @View( value = VIEW_MANAGE_FORMS, defaultView = true )
    public String getManageForms( HttpServletRequest request )
    {
        AdminUser adminUser = getUser( );
        Plugin plugin = getPlugin( );
        Locale locale = getLocale( );
        List<FormAction> listFormActions;
        List<FormAction> listAuthorizedFormActions;
        _form = new Form( );
        _formMessage = new FormMessage( );

        _strCurrentPageIndex = AbstractPaginator.getPageIndex( request, AbstractPaginator.PARAMETER_PAGE_INDEX, _strCurrentPageIndex );
        _nItemsPerPage = AbstractPaginator.getItemsPerPage( request, AbstractPaginator.PARAMETER_ITEMS_PER_PAGE, _nItemsPerPage, _nDefaultItemsPerPage );
        
        buildFormItemSortConfiguration( request );
        
        List<Form> listForms = FormHome.getFormListSorted( _formItemSortConfig );
        listForms = (List<Form>) AdminWorkgroupService.getAuthorizedCollection( listForms, (User) adminUser );

        List<Integer> formIds = listForms.stream( ).map( Form::getId ).collect( Collectors.toList( ) );
        Map<Integer, Integer> finalCountByFormId = StepHome.countFinalStepsByFormIds( formIds );
        Map<String, Boolean> formsWithFinalStep = new HashMap<>( );
        for ( Form f : listForms )
        {
            int n = finalCountByFormId.getOrDefault( f.getId( ), 0 );
            formsWithFinalStep.put( Integer.toString( f.getId( ) ), n > 0 );
        }

        Models model = getRequestModel( );
        LocalizedPaginator<Form> paginator = new LocalizedPaginator<>( listForms, _nItemsPerPage, getJspManageForm( request ), PARAMETER_PAGE_INDEX,
                _strCurrentPageIndex, getLocale( ) );

        listFormActions = FormActionHome.selectAllFormActions( plugin, locale );

        for ( Form form : paginator.getPageItems( ) )
        {
            listAuthorizedFormActions = (List<FormAction>) RBACService.getAuthorizedActionsCollection( listFormActions, form, (User) getUser( ) );
            form.setActions( listAuthorizedFormActions );
            form.setCurrentNumberResponse( FormHome.getNumberOfResponseForms( form.getId( ) ) );
        }

        String strTimespamp = Long.toString( new Date( ).getTime( ) );
        Map<String, String> formIdToToken = paginator.getPageItems( ).stream( ).filter( f -> !f.isActive( ) )
                .collect( Collectors.toMap( f -> Integer.toString( f.getId( ) ), f -> FormsUtils.getInactiveBypassToken( f, strTimespamp ) ) );

        model.put( MARK_PAGINATOR, paginator );
        model.put( MARK_NB_ITEMS_PER_PAGE, EMPTY_STRING + _nItemsPerPage );

        model.put( MARK_FORM_LIST, paginator.getPageItems( ) );
        model.put( MARK_LOCALE, getLocale( ) );
        boolean bPermissionCreateForms = RBACService.isAuthorized( Form.RESOURCE_TYPE, RBAC.WILDCARD_RESOURCES_ID, FormsResourceIdService.PERMISSION_CREATE,
                (User) adminUser );
        model.put( MARK_PERMISSION_CREATE_FORMS, bPermissionCreateForms );
        model.put( MARK_FORM_CREATION_ACTIONS, bPermissionCreateForms
                ? _formCreationActionProviders.stream( ).filter( provider -> provider.isAuthorized( adminUser ) ).collect( Collectors.toList( ) )
                : Collections.emptyList( ) );
        model.put( MARK_IS_ACTIVE_KIBANA_FORMS_PLUGIN, PluginService.isPluginEnable( KIBANA_FORMS_PLUGIN_NAME ) );
        model.put( FormsConstants.MARK_TIMESTAMP, strTimespamp );
        model.put( FormsConstants.MARK_INACTIVEBYPASSTOKENS, formIdToToken );
        model.put( SecurityTokenService.MARK_TOKEN, _securityTokenService.getToken( request, ACTION_CREATE_FORM ) );
        // The form actions that call an action of a controller by a link (duplicateForm...) carry its token
        model.put( MARK_LINK_TOKENS, FormsUtils.getFormActionLinkTokens( request, listFormActions ) );
        model.put( MARK_FORMS_WITH_FINAL_STEP, formsWithFinalStep );
        model.put( FormsConstants.MARK_PROD_URL, AppPathService.getProdUrl( request ) );
        setPageTitleProperty( EMPTY_STRING );

        HtmlTemplate templateList = getTemplateWithPageToken( TEMPLATE_MANAGE_FORMS, locale, request );

        return getAdminPage( templateList.getHtml( ) );
    }

    /**
     * Returns the form to create a form
     *
     * @param request
     *            The Http request
     * @return the html code of the form form
     * @throws AccessDeniedException
     *             the possible AccessDeniedException
     */
    @View( VIEW_CREATE_FORM )
    public String getCreateForm( HttpServletRequest request ) throws AccessDeniedException
    {
        checkUserPermission( Form.RESOURCE_TYPE, RBAC.WILDCARD_RESOURCES_ID, FormsResourceIdService.PERMISSION_CREATE, request, null );

        _uploadHandler.removeSessionFiles( request.getSession( ) );
        _form = ( _form != null ) ? _form : new Form( );
        _formMessage = ( _formMessage != null ) ? _formMessage : new FormMessage( );

        _formMessage.setEndMessage( I18nService.getLocalizedString( FormsConstants.FORM_DEFAULT_END_MESSAGE, getLocale( ) ) );

        Models model = getRequestModel( );

        if ( _workflowService.isAvailable( ) )
        {
            AdminUser adminUser = getUser( );
            ReferenceList referenceList = _workflowService.getWorkflowsEnabled( (User) adminUser, getLocale( ) );
            model.put( MARK_WORKFLOW_REF_LIST, referenceList );
        }
        
        ReferenceList workGroupReferenceList = AdminWorkgroupService.getUserWorkgroups( getUser( ), getLocale( ) );
        model.put( MARK_WORKGROUP_REF_LIST, workGroupReferenceList );
        String strDefaultWorkGroup = AdminWorkgroupService.ALL_GROUPS;
        if ( workGroupReferenceList.size( ) == 2 )
        {
            strDefaultWorkGroup = workGroupReferenceList.stream( ).map( ReferenceItem::getCode )
                    .filter( code -> !AdminWorkgroupService.ALL_GROUPS.equals( code ) )
                    .findFirst( )
                    .orElse( AdminWorkgroupService.ALL_GROUPS );
        }
        model.put( FormsConstants.MARK_DEFAULT_VALUE_WORKGROUP_KEY, strDefaultWorkGroup );

        if ( _accessControlService.isAvailable( ) )
        {
            AdminUser adminUser = getUser( );
            ReferenceList referenceList = _accessControlService.getAccessControlsEnabled( adminUser, getLocale( ) );
            model.put( MARK_ACCESSCONTROL_REF_LIST, referenceList );
        }

        ReferenceList formCategoryList = _formCategoryService.getFormCategoryReferenceList( );

        model.put( MARK_BREADCRUMB_TYPE, BreadcrumbManager.getRefListBreadcrumb( ) );
        model.put( MARK_FORM, _form );
        model.put( MARK_FORM_MESSAGE, _formMessage );
        model.put( MARK_LOCALE, getLocale( ).getLanguage( ) );
        model.put( MARK_WEBAPP_URL, AppPathService.getBaseUrl( request ) );
        model.put( MARK_IS_ACTIVE_CAPTCHA, _captchaService.isResolvable( ) );
        model.put( MARK_UPLOAD_HANDLER, _uploadHandler );
        model.put( MARK_FORM_CATEGORY_LIST, formCategoryList );

        return getPage( PROPERTY_PAGE_TITLE_CREATE_FORM, TEMPLATE_CREATE_FORM );
    }

    /**
     * Process the data capture form of a new form
     *
     * @param request
     *            The Http Request
     * @return The Jsp URL of the process result
     * @throws AccessDeniedException
     */
    @Action( ACTION_CREATE_FORM )
    public String doCreateForm( HttpServletRequest request ) throws AccessDeniedException
    {
        checkUserPermission( Form.RESOURCE_TYPE, RBAC.WILDCARD_RESOURCES_ID, FormsResourceIdService.PERMISSION_CREATE, request, null );

        populateEditable( _form, request, FORM_EDITABLE_FIELDS );
        populateEditable( _formMessage, request, FORM_MESSAGE_EDITABLE_FIELDS );

        if ( !validateForm( _form ) || !validateBean( _formMessage, VALIDATION_ATTRIBUTES_PREFIX ) )
        {
            return redirectView( request, VIEW_CREATE_FORM );
        }

        _form.setLogo( getLogoFromRequest( request ) );
        if ( _form.getLogo( ) != null )
        {
            FileHome.create( _form.getLogo( ) );
        }
        FormHome.create( _form );

        _formMessage.setIdForm( _form.getId( ) );
        FormMessageHome.create( _formMessage );

        if ( _accessControlService.isAvailable( ) )
        {
            int idAccessControl = NumberUtils.toInt( request.getParameter( PARAMETER_ID_ACCESS_CONTROL ), -1 );
            _accessControlService.linkResourceToAccessControl( _form.getId( ), Form.RESOURCE_TYPE, idAccessControl );
        }

        logAdminAction( AccessLoggerConstants.EVENT_TYPE_CREATE, "forms.createForm", Map.of( "id_form", _form.getId( ), "published", _form.isActive( ) ) );
        addInfo( INFO_FORM_CREATED, getLocale( ) );

        return redirectView( request, VIEW_MANAGE_FORMS );
    }

    /**
     * Manages the removal form of a form whose identifier is in the http request
     *
     * @param request
     *            The Http request
     * @return the html code to confirm
     * @throws AccessDeniedException
     *             Access denied exception if user isn't authorized
     */
    @View( value = VIEW_CONFIRM_REMOVE_FORM , securityTokenAction = ACTION_REMOVE_FORM )
    public String getConfirmRemoveForm( HttpServletRequest request ) throws AccessDeniedException
    {
        int nId = -1;
        try
        {
            nId = Integer.parseInt( request.getParameter( FormsConstants.PARAMETER_ID_FORM ) );
        }
        catch( NumberFormatException ne )
        {
            LOGGER.debug( "The id of the request is not a number" );

            return redirectView( request, VIEW_MANAGE_FORMS );
        }

        checkUserPermission( Form.RESOURCE_TYPE, String.valueOf( nId ), FormsResourceIdService.PERMISSION_DELETE, request, null );
        checkWorkgroupPermission(nId, request);

        Form formToBeDeleted = FormHome.findByPrimaryKey( nId );
        String strConfirmRemoveMessage = formToBeDeleted.isActive( ) ? MESSAGE_CONFIRM_REMOVE_ACTIVE_FORM : MESSAGE_CONFIRM_REMOVE_FORM;

        UrlItem url = new UrlItem( getActionUrl( ACTION_REMOVE_FORM ) );
        url.addParameter( FormsConstants.PARAMETER_ID_FORM, nId );

        String strMessageUrl = AdminMessageService.getMessageUrl( request, strConfirmRemoveMessage,
                new Object[ ] { formToBeDeleted.getTitle( ) }, url.getUrl( ), AdminMessage.TYPE_CONFIRMATION );

        return redirect( request, strMessageUrl );

    }

    /**
     * Manages the copy of a form whose identifier is in the http request
     *
     * @param request
     *            The Http request
     * @return the html code to confirm
     * @throws AccessDeniedException
     */
    @Action( ACTION_DUPLICATE_FORM )
    public String doDuplicateForm( HttpServletRequest request ) throws AccessDeniedException
    {
        int nId = -1;

        try
        {
            nId = Integer.parseInt( request.getParameter( FormsConstants.PARAMETER_ID_FORM ) );
        }
        catch( NumberFormatException ne )
        {
            LOGGER.debug( "The id of the request is not a number" );
            return redirectView( request, VIEW_MANAGE_FORMS );
        }

        checkUserPermission( Form.RESOURCE_TYPE, String.valueOf( nId ), FormsResourceIdService.PERMISSION_MODIFY, request, ACTION_CREATE_FORM );
        checkWorkgroupPermission(nId, request);
        
        if ( nId != FormsConstants.DEFAULT_ID_VALUE )
        {
            try
            {
                String json = _formJsonService.jsonExportForm( nId );
                ImportReport report = new ImportReport( getLocale( ) );
                _formJsonService.jsonImportForm( json, nId, report );
                logAdminAction( AccessLoggerConstants.EVENT_TYPE_CREATE, "forms.copyForm", Map.of( "id_form", report.getIdForm( ), "id_form_source", nId ) );
                addInfo( INFO_FORM_COPIED, getLocale( ) );
                report.getMessages( ).forEach( this::addWarning );
            }
            catch( JsonProcessingException | FormJsonImportException e )
            {
                LOGGER.error( "Forms : the form {} could not be copied", nId, e );
                addError( ERROR_FORM_NOT_COPIED, getLocale( ) );
            }
            catch( AppException e )
            {
                // the copy is rolled back as a whole; the stack trace is already logged by AppException
                LOGGER.error( "Forms : the form {} could not be copied, nothing has been saved: {}", nId, e.getMessage( ) );
                addError( ERROR_FORM_NOT_COPIED, getLocale( ) );
            }
        }

        return redirectView( request, VIEW_MANAGE_FORMS );
    }

    /**
     * Handles the removal form of a form
     *
     * @param request
     *            The Http request
     * @return the jsp URL to display the form to manage forms
     * @throws AccessDeniedException
     *             AccessDeniedException if user isn't authorized to delete the form
     */
    @Action( ACTION_REMOVE_FORM )
    public String doRemoveForm( HttpServletRequest request ) throws AccessDeniedException
    {
        int nId = -1;
        try
        {
            nId = Integer.parseInt( request.getParameter( FormsConstants.PARAMETER_ID_FORM ) );
        }
        catch( NumberFormatException ne )
        {
            LOGGER.debug( "The id of the request is not a number" );

            return redirectView( request, VIEW_MANAGE_FORMS );
        }

        checkUserPermission( Form.RESOURCE_TYPE, String.valueOf( nId ), FormsResourceIdService.PERMISSION_DELETE, request, null );
        checkWorkgroupPermission(nId, request);

        if ( _accessControlService.isAvailable( ) )
        {
            // This will delete the remove the link between resource & access control.
            _accessControlService.linkResourceToAccessControl( nId, Form.RESOURCE_TYPE, -1 );
        }

        int nResponses = _formService.removeForm( nId, getUser( ) );
        logAdminAction( AccessLoggerConstants.EVENT_TYPE_DELETE, "forms.removeForm", Map.of( "id_form", nId, "responses", nResponses ) );

        addInfo( INFO_FORM_REMOVED, getLocale( ) );

        return redirectView( request, VIEW_MANAGE_FORMS );
    }

    /**
     * Returns the form to update info about a form
     *
     * @param request
     *            The Http request
     * @return The HTML form to update info
     * @throws AccessDeniedException
     *             Access denied exception if the user isn't authorized to view the form config page
     */
    @View( VIEW_MODIFY_FORM )
    public String getModifyForm( HttpServletRequest request ) throws AccessDeniedException
    {
        int nId = NumberUtils.toInt( request.getParameter( FormsConstants.PARAMETER_ID_FORM ), FormsConstants.DEFAULT_ID_VALUE );

        if ( nId == FormsConstants.DEFAULT_ID_VALUE )
        {
            return redirectView( request, VIEW_MANAGE_FORMS );
        }

        checkUserPermission( Form.RESOURCE_TYPE, String.valueOf( nId ), FormsResourceIdService.PERMISSION_MODIFY_PARAMS, request, null );
        checkWorkgroupPermission(nId, request);

        Form formToBeModified = FormHome.findByPrimaryKey( nId );

        if ( formToBeModified != null )
        {
            _uploadHandler.removeSessionFiles( request.getSession( ) );
            setFormResponseMessage( formToBeModified.getId( ) );

            boolean hasFinalStep = !StepHome.countFinalStepsByFormIds( Collections.singletonList ( formToBeModified.getId ( ) ) ).getOrDefault( formToBeModified.getId( ), 0 ).equals( 0 );

            AdminUser adminUser = getUser( );
            ReferenceList formCategoryList = _formCategoryService.getFormCategoryReferenceList( );

            Models model = getRequestModel( );
            model.put( MARK_FORM, formToBeModified );
            model.put( MARK_FORM_MESSAGE, _formMessage );
            model.put( MARK_LOCALE, getLocale( ).getLanguage( ) );
            model.put( MARK_WEBAPP_URL, AppPathService.getBaseUrl( request ) );
            model.put( MARK_UPLOAD_HANDLER, _uploadHandler );
            model.put( MARK_FORM_CATEGORY_LIST, formCategoryList );
            model.put( MARK_FORM_HAS_FINAL_STEP, hasFinalStep );

            if ( formToBeModified.getLogo( ) != null )
            {
                File logo = FileHome.findByPrimaryKey( formToBeModified.getLogo( ).getIdFile( ) );
                if (logo != null && logo.getPhysicalFile( ) != null)
                {
                	PhysicalFile physicalFile = PhysicalFileHome.findByPrimaryKey( logo.getPhysicalFile( ).getIdPhysicalFile( ) );
                	if (physicalFile != null)
                	{
                		MultipartItem fileItem = new GenAttFileItem( physicalFile.getValue( ), logo.getTitle( ) );
                        _uploadHandler.addFileItemToUploadedFilesList( fileItem, PARAMETER_LOGO, request );
                	}
                }
            }

            if ( _workflowService.isAvailable( ) )
            {
                ReferenceList referenceList = _workflowService.getWorkflowsEnabled( (User) adminUser, getLocale( ) );
                model.put( MARK_WORKFLOW_REF_LIST, referenceList );
            }
            
            ReferenceList workGroupReferenceList = AdminWorkgroupService.getUserWorkgroups(getUser(), getLocale());
            model.put( MARK_WORKGROUP_REF_LIST, workGroupReferenceList );
            model.put(FormsConstants.MARK_DEFAULT_VALUE_WORKGROUP_KEY, AdminWorkgroupService.ALL_GROUPS);

            if ( _accessControlService.isAvailable( ) )
            {
                ReferenceList referenceList = _accessControlService.getAccessControlsEnabled( adminUser, getLocale( ) );
                model.put( MARK_ACCESSCONTROL_REF_LIST, referenceList );
                model.put( MARK_ACCESSCONTROL_ID,
                        _accessControlService.findAccessControlForResource( formToBeModified.getId( ), Form.RESOURCE_TYPE ) );
            }

            model.put( MARK_BREADCRUMB_TYPE, BreadcrumbManager.getRefListBreadcrumb( ) );
            model.put( MARK_IS_ACTIVE_CAPTCHA, _captchaService.isResolvable( ) );
            model.put( FormsConstants.MARK_PROD_URL, AppPathService.getProdUrl( request ) );
            ExtendableResourcePluginActionManager.fillModel( request, getUser( ), model, "*", FormResponse.RESOURCE_TYPE + "_" + nId );

            return getPage( PROPERTY_PAGE_TITLE_MODIFY_FORM, TEMPLATE_MODIFY_FORM );
        }

        return redirectView( request, VIEW_MANAGE_FORMS );
    }

    @View( value = VIEW_MANAGE_QUESTION_PUBLICATION, securityTokenAction = ACTION_MODIFY_FORM_QUESTIONS_PUBLICATION )
    public String getManageQuestionPublication( HttpServletRequest request ) throws AccessDeniedException
    {
        int nId = NumberUtils.toInt( request.getParameter( FormsConstants.PARAMETER_ID_FORM ), FormsConstants.DEFAULT_ID_VALUE );

        if ( nId == FormsConstants.DEFAULT_ID_VALUE )
        {
            return redirectView( request, VIEW_MANAGE_FORMS );
        }

        checkUserPermission( Form.RESOURCE_TYPE, String.valueOf( nId ), FormsResourceIdService.PERMISSION_MODIFY_PARAMS, request, null );

        Form formToBeModified = FormHome.findByPrimaryKey( nId );

        if ( formToBeModified == null )
        {
            return redirectView( request, VIEW_MANAGE_FORMS );
        }
        
        checkWorkgroupPermission(formToBeModified, request);

        List<Question> questionList = QuestionHome.getQuestionListByIdFormInQuestionOrder( formToBeModified.getId( ) );

        Models model = getRequestModel( );
        model.put( MARK_FORM, formToBeModified );
        model.put( MARK_QUESTIONLIST, questionList );
        model.put( MARK_FORM_MESSAGE, _formMessage );
        model.put( FormsConstants.MARK_PROD_URL, AppPathService.getProdUrl( request ) );

        return getPage( PROPERTY_PAGE_TITLE_MODIFY_FORM, TEMPLATE_MANAGE_QUESTION_PUBLICATION );
    }

    /**
     * Set the _formMessage
     * 
     * @param nIdForm
     *            The FormMessage FormId
     */
    private void setFormResponseMessage( int nIdForm )
    {
        _formMessage = FormMessageHome.findByForm( nIdForm );

        if ( _formMessage == null )
        {
            _formMessage = new FormMessage( );
            _formMessage.setEndMessage( I18nService.getLocalizedString( FormsConstants.FORM_DEFAULT_END_MESSAGE, getLocale( ) ) );
        }
    }

    /**
     * Returns the form to update info about a form
     *
     * @param request
     *            The Http request
     * @return The HTML form to update info
     * @throws AccessDeniedException
     *             Access denied exception if the user isn't authorized to view the form config page
     */
    @View( value = VIEW_MODIFY_PUBLICATION, securityTokenAction = ACTION_MODIFY_FORM )
    public String getModifyFormPublication( HttpServletRequest request ) throws AccessDeniedException
    {
        int nId = NumberUtils.toInt( request.getParameter( FormsConstants.PARAMETER_ID_FORM ), FormsConstants.DEFAULT_ID_VALUE );

        if ( nId == FormsConstants.DEFAULT_ID_VALUE )
        {
            return redirectView( request, VIEW_MANAGE_FORMS );
        }
        checkUserPermission( Form.RESOURCE_TYPE, String.valueOf( nId ), FormsResourceIdService.PERMISSION_MODIFY_PARAMS, request, null );
        checkWorkgroupPermission(nId, request);

        Form formToBeModified = FormHome.findByPrimaryKey( nId );

        if ( formToBeModified != null )
        {
            Models model = getRequestModel( );

            setFormResponseMessage( formToBeModified.getId( ) );

            model.put( MARK_FORM_MESSAGE, _formMessage );
            model.put( MARK_FORM, formToBeModified );
            model.put( MARK_LOCALE, getLocale( ).getLanguage( ) );

            return getPage( PROPERTY_PAGE_TITLE_MODIFY_FORM, TEMPLATE_MODIFY_FORM_PUBLICATION );
        }

        return redirectView( request, VIEW_MANAGE_FORMS );

    }

    /**
     * Process the change form of a form
     *
     * @param request
     *            The Http request
     * @return The Jsp URL of the process result
     * @throws AccessDeniedException
     *             AccessDeniedException if the user isn'y authorized to process the modification of params of a form
     */
    @Action( ACTION_MODIFY_FORM )
    public String doModifyForm( HttpServletRequest request ) throws AccessDeniedException
    {
        int nId = -1;
        try
        {
            nId = Integer.parseInt( request.getParameter( FormsConstants.PARAMETER_ID_FORM ) );
        }
        catch( NumberFormatException ne )
        {
            LOGGER.debug( "The id of the request is not a number" );
            addError( ERROR_FORM_NOT_UPDATED, getLocale( ) );
            return redirectView( request, VIEW_MANAGE_FORMS );
        }

        checkUserPermission( Form.RESOURCE_TYPE, String.valueOf( nId ), FormsResourceIdService.PERMISSION_MODIFY_PARAMS, request, null );

        _form = FormHome.findByPrimaryKey( nId );

        if ( _form == null )
        {
            addError( ERROR_FORM_NOT_UPDATED, getLocale( ) );
            return redirectView( request, VIEW_MANAGE_FORMS );
        }
        
        checkWorkgroupPermission(_form, request);

        _formMessage = FormMessageHome.findByForm( _form.getId( ) );

        populateEditable( _form, request, FORM_EDITABLE_FIELDS );
        populateEditable( _formMessage, request, FORM_MESSAGE_EDITABLE_FIELDS );

        if ( !validateForm( _form ) || !validateBean( _formMessage, VALIDATION_ATTRIBUTES_PREFIX ) )
        {
            return redirect( request, VIEW_MODIFY_FORM, FormsConstants.PARAMETER_ID_FORM, _form.getId( ) );
        }

        if ( _form.getLogo( ) != null )
        {
            FileHome.remove( _form.getLogo( ).getIdFile( ) );
            _form.setLogo( null );
        }
        _form.setLogo( getLogoFromRequest( request ) );
        if ( _form.getLogo( ) != null )
        {
            FileHome.create( _form.getLogo( ) );
        }

        FormHome.update( _form );
        _formService.fireFormResponseEventUpdate( _form );

        if ( _formMessage.getId( ) == 0 )
        {
            FormMessageHome.create( _formMessage );
        }
        else
        {
            FormMessageHome.update( _formMessage );
        }

        if ( _accessControlService.isAvailable( ) )
        {
            int idAccessControl = getAccessControlToLink( NumberUtils.toInt( request.getParameter( PARAMETER_ID_ACCESS_CONTROL ), -1 ),
                    _accessControlService.findAccessControlForResource( _form.getId( ), Form.RESOURCE_TYPE ),
                    _accessControlService.getAccessControlsEnabled( getUser( ), getLocale( ) ) );
            _accessControlService.linkResourceToAccessControl( _form.getId( ), Form.RESOURCE_TYPE, idAccessControl );
        }

        logAdminAction( AccessLoggerConstants.EVENT_TYPE_MODIFY, "forms.modifyForm", Map.of( "id_form", _form.getId( ), "published", _form.isActive( ) ) );
        addInfo( INFO_FORM_UPDATED, getLocale( ) );

        return redirectView( request, VIEW_MANAGE_FORMS );
    }

    /**
     * Gives the access control to link to the form after its modification. The select only offers the enabled access controls of the workgroups
     * of the user: when the form is linked to another one (disabled, or of another workgroup), the select shows "-" and the link is kept, unless
     * the user chose one of the offered access controls. A posted value that is not offered is ignored.
     *
     * @param nIdPosted
     *            the access control posted by the form, -1 for none
     * @param nIdCurrent
     *            the access control linked to the form, -1 for none
     * @param listSelectable
     *            the access controls offered to the user (with the "-" item)
     * @return the access control to link, -1 for none
     */
    static int getAccessControlToLink( int nIdPosted, int nIdCurrent, ReferenceList listSelectable )
    {
        boolean bPostedOffered = nIdPosted == -1 || isOffered( listSelectable, nIdPosted );
        boolean bCurrentOffered = nIdCurrent == -1 || isOffered( listSelectable, nIdCurrent );
        if ( !bPostedOffered || ( nIdPosted == -1 && !bCurrentOffered ) )
        {
            return nIdCurrent;
        }
        return nIdPosted;
    }

    private static boolean isOffered( ReferenceList listSelectable, int nIdAccessControl )
    {
        return listSelectable != null && listSelectable.stream( ).anyMatch( item -> String.valueOf( nIdAccessControl ).equals( item.getCode( ) ) );
    }

    /**
     * Process the change of the publication dates of a form: only the availability dates are updated, the other settings of the form (maximum number of
     * responses, counting of the responses, options, logo, access control) are kept
     *
     * @param request
     *            The Http request
     * @return The Jsp URL of the process result
     * @throws AccessDeniedException
     *             AccessDeniedException if the user isn't authorized to modify the params of the form
     */
    @Action( value = ACTION_MODIFY_PUBLICATION, securityTokenAction = ACTION_MODIFY_FORM )
    public String doModifyFormPublication( HttpServletRequest request ) throws AccessDeniedException
    {
        int nId = NumberUtils.toInt( request.getParameter( FormsConstants.PARAMETER_ID_FORM ), FormsConstants.DEFAULT_ID_VALUE );
        if ( nId == FormsConstants.DEFAULT_ID_VALUE )
        {
            addError( ERROR_FORM_NOT_UPDATED, getLocale( ) );
            return redirectView( request, VIEW_MANAGE_FORMS );
        }

        checkUserPermission( Form.RESOURCE_TYPE, String.valueOf( nId ), FormsResourceIdService.PERMISSION_MODIFY_PARAMS, request, null );

        Form form = FormHome.findByPrimaryKey( nId );
        if ( form == null )
        {
            addError( ERROR_FORM_NOT_UPDATED, getLocale( ) );
            return redirectView( request, VIEW_MANAGE_FORMS );
        }

        checkWorkgroupPermission( form, request );

        Form formPosted = new Form( );
        populate( formPosted, request, request.getLocale( ) );
        form.setAvailabilityStartDate( formPosted.getAvailabilityStartDate( ) );
        form.setAvailabilityEndDate( formPosted.getAvailabilityEndDate( ) );

        if ( !validateForm( form ) )
        {
            return redirect( request, VIEW_MODIFY_PUBLICATION, FormsConstants.PARAMETER_ID_FORM, form.getId( ) );
        }

        FormHome.update( form );
        _formService.fireFormResponseEventUpdate( form );
        logAdminAction( AccessLoggerConstants.EVENT_TYPE_MODIFY, "forms.modifyPublication",
                Map.of( "id_form", form.getId( ), "published", form.isActive( ) ) );

        addInfo( INFO_FORM_UPDATED, getLocale( ) );

        return redirectView( request, VIEW_MANAGE_FORMS );
    }

    /**
     * Process the change of publication statut of a form question
     *
     * @param request
     *            The Http request
     * @return The Jsp URL of the process result
     * @throws AccessDeniedException
     *             AccessDeniedException if the user isn'y authorized to process the modification of params of a form
     */
    @Action( ACTION_MODIFY_FORM_QUESTIONS_PUBLICATION )
    public String doModifyFormQuestionsPublication( HttpServletRequest request ) throws AccessDeniedException
    {
        int nId = NumberUtils.toInt( request.getParameter( FormsConstants.PARAMETER_ID_FORM ), NumberUtils.INTEGER_MINUS_ONE );

        Form formToBeModified = FormHome.findByPrimaryKey( nId );

        if ( formToBeModified == null )
        {
            return redirectView( request, VIEW_MANAGE_FORMS );
        }
        // the published flag of a question opens the files of the published responses to anonymous users: the permission of the view is required
        checkUserPermission( Form.RESOURCE_TYPE, String.valueOf( nId ), FormsResourceIdService.PERMISSION_MODIFY_PARAMS, request, null );
        checkWorkgroupPermission( formToBeModified, request );

        List<Question> questionList = QuestionHome.getListQuestionByIdForm( formToBeModified.getId( ) );

        String [ ] questionPublished = request.getParameterValues( "questionPublished" );
        Boolean published = false;

        for ( Question question : questionList )
        {
            if ( questionPublished != null )
            {
                published = Arrays.asList( questionPublished ).contains( String.valueOf( question.getId( ) ) );
            }
            Entry entry = question.getEntry( );
            _formService.saveOrUpdateField( entry, IEntryTypeService.FIELD_PUBLISHED, null, String.valueOf( published ) );
            QuestionHome.update( question );
        }

        Map<String, String> mapParameters = new LinkedHashMap<>( );
        mapParameters.put( FormsConstants.PARAMETER_ID_FORM, String.valueOf( nId ) );

        logAdminAction( AccessLoggerConstants.EVENT_TYPE_MODIFY, "forms.modifyQuestionsPublication", Map.of( "id_form", nId, "questions", questionList.size( ) ) );
        addInfo( INFO_FORM_UPDATED, getLocale( ) );

        return redirect( request, VIEW_MANAGE_QUESTION_PUBLICATION, mapParameters );
    }

    private File getLogoFromRequest( HttpServletRequest request )
    {
        _uploadHandler.addFilesUploadedSynchronously( request, PARAMETER_LOGO );
        List<MultipartItem> listUploadedFileItems = _uploadHandler.getListUploadedFiles( PARAMETER_LOGO, request.getSession( ) );
        for ( MultipartItem fileItem : listUploadedFileItems )
        {
        	if (fileItem != null)
            {
            	File file = new File( );
                file.setTitle( fileItem.getName( ) );
                file.setSize( ( fileItem.getSize( ) < Integer.MAX_VALUE ) ? (int) fileItem.getSize( ) : Integer.MAX_VALUE );
                file.setMimeType( FileSystemUtil.getMIMEType( file.getTitle( ) ) );

                PhysicalFile physicalFile = new PhysicalFile( );
                physicalFile.setValue( fileItem.get( ) );
                file.setPhysicalFile( physicalFile );
                return file;
            }
        }
        return null;
    }

    /**
     * Validate the form field values
     * 
     * @param form
     *            the Form to validate
     * 
     * @return True if the form is valid
     */
    private boolean validateForm( Form form )
    {

        boolean bIsFormValid = validateBean( form, VALIDATION_ATTRIBUTES_PREFIX );

        if ( form.getAvailabilityStartDate( ) != null && form.getAvailabilityEndDate( ) != null
                && form.getAvailabilityStartDate( ).after( form.getAvailabilityEndDate( ) ) )
        {
            addError( ERROR_FORM_DATE_START_AFTER_END, getLocale( ) );
            bIsFormValid = false;

        }
        return bIsFormValid;

    }

    /**
     * Downloads a form as a JSON file, when reached through the controller (action doExportJson). The response is taken from the request context: the
     * MVC parameter binder only provides the request to the controller methods.
     *
     * @param request
     *            The HTTP request
     * @throws AccessDeniedException
     *             if the user cannot modify the form
     */
    @Action( ACTION_EXPORT_FORM )
    public void doExportJson( HttpServletRequest request ) throws AccessDeniedException
    {
        doExportJson( request, LocalVariables.getResponse( ) );
    }

    /**
     * Downloads a form as a JSON file, for a user allowed to modify it (RBAC permission and workgroup). Called directly by export/DoExportFormJson.jsp.
     *
     * @param request
     *            The HTTP request
     * @param response
     *            The HTTP response the file is written to
     * @throws AccessDeniedException
     *             if the user cannot modify the form
     */
    public void doExportJson( HttpServletRequest request, HttpServletResponse response ) throws AccessDeniedException
    {
        int nId = NumberUtils.toInt( request.getParameter( FormsConstants.PARAMETER_ID_FORM ), FormsConstants.DEFAULT_ID_VALUE );

        if ( nId == FormsConstants.DEFAULT_ID_VALUE )
        {
            return;
        }

        checkUserPermission( Form.RESOURCE_TYPE, String.valueOf( nId ), FormsResourceIdService.PERMISSION_MODIFY, request, null );
        checkWorkgroupPermission( nId, request );

        String content;
        try
        {
            content = _formJsonService.jsonExportForm( nId );
            Form form = FormHome.findByPrimaryKey( nId );
            MVCUtils.addDownloadHeaderToResponse( response, FileUtil.normalizeFileName( form.getTitle( ) ) + ".json", "application/json" );
            ResponseBodyWriter.write( response, content );
            logAdminAction( AccessLoggerConstants.EVENT_TYPE_READ, "forms.exportForm", Map.of( "id_form", nId ) );
        }
        catch( JsonProcessingException e )
        {
            LOGGER.error( "Forms : the form {} could not be exported", nId, e );
            addError( ERROR_FORM_NOT_COPIED, getLocale( ) );
        }
        catch( IOException e )
        {
            // the browser closed the connection
            LOGGER.debug( "Forms : the export of the form {} could not be sent: {}", nId, e.getClass( ).getSimpleName( ) );
            addError( ERROR_FORM_NOT_COPIED, getLocale( ) );
        }
    }

    @Action( value = ACTION_IMPORT_FORM, securityTokenDisabled = true )
    public String doImportJson( HttpServletRequest request ) throws AccessDeniedException
    {
        checkUserPermission( Form.RESOURCE_TYPE, RBAC.WILDCARD_RESOURCES_ID, FormsResourceIdService.PERMISSION_CREATE, request, ACTION_CREATE_FORM );
        MultipartHttpServletRequest multipartRequest = (MultipartHttpServletRequest) request;
        MultipartItem fileItem = multipartRequest.getFile( PARAMETER_JSON_FILE );
        try
        {
            ImportReport report = new ImportReport( getLocale( ) );
            _formJsonService.jsonImportForm( new String( fileItem.get( ), StandardCharsets.UTF_8 ), FormsConstants.DEFAULT_ID_VALUE, report );
            logAdminAction( AccessLoggerConstants.EVENT_TYPE_CREATE, "forms.importForm", Map.of( "id_form", report.getIdForm( ) ) );
            addInfo( INFO_FORM_CREATED, getLocale( ) );
            report.getMessages( ).forEach( this::addWarning );
        }
        catch( JsonProcessingException | FormJsonImportException e )
        {
            // the file comes from the user, who gets a message; the text of the error can quote the file, it is not written
            LOGGER.debug( "Forms : the form could not be imported, the file is not valid: {}", e.getClass( ).getSimpleName( ) );
            addError( ERROR_FORM_NOT_IMPORTED, getLocale( ) );
        }
        catch( AppException e )
        {
            // an error of the database (a derived entry type created at the same time by another import, for instance): the import is rolled back as a
            // whole and the stack trace is already logged by AppException
            LOGGER.error( "Forms : the form could not be imported, nothing has been saved: {}", e.getMessage( ) );
            addError( ERROR_FORM_IMPORT_FAILED, getLocale( ) );
        }
        return redirectView( request, VIEW_MANAGE_FORMS );
    }
}
