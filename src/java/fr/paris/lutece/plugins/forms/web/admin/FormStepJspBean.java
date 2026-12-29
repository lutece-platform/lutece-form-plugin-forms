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
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import fr.paris.lutece.portal.util.mvc.utils.MVCUtils;
import jakarta.enterprise.context.SessionScoped;
import jakarta.inject.Inject;
import jakarta.inject.Named;
import jakarta.servlet.http.HttpServletRequest;

import jakarta.servlet.http.HttpServletResponse;
import org.apache.commons.collections.CollectionUtils;
import org.apache.commons.lang3.math.NumberUtils;

import com.fasterxml.jackson.core.JsonProcessingException;

import fr.paris.lutece.plugins.forms.service.json.ImportReport;
import fr.paris.lutece.plugins.forms.business.ControlHome;
import fr.paris.lutece.plugins.forms.business.ControlType;
import fr.paris.lutece.plugins.forms.business.Form;
import fr.paris.lutece.plugins.forms.business.FormHome;
import fr.paris.lutece.plugins.forms.business.FormLayout;
import fr.paris.lutece.plugins.forms.business.FormResponseStepHome;
import fr.paris.lutece.plugins.forms.business.Step;
import fr.paris.lutece.plugins.forms.business.StepHome;
import fr.paris.lutece.plugins.forms.business.Transition;
import fr.paris.lutece.plugins.forms.business.TransitionHome;
import fr.paris.lutece.plugins.forms.exception.FormJsonImportException;
import fr.paris.lutece.plugins.forms.service.FormService;
import fr.paris.lutece.plugins.forms.service.FormGraphExportService;
import fr.paris.lutece.plugins.forms.service.FormsResourceIdService;
import fr.paris.lutece.plugins.forms.service.StepService;
import fr.paris.lutece.plugins.forms.service.json.FormJsonService;
import fr.paris.lutece.plugins.forms.service.json.StepJsonData;
import fr.paris.lutece.plugins.forms.util.FormsConstants;
import fr.paris.lutece.plugins.forms.util.FormsUtils;
import fr.paris.lutece.portal.service.admin.AccessDeniedException;
import fr.paris.lutece.portal.service.message.AdminMessage;
import fr.paris.lutece.portal.service.message.AdminMessageService;
import fr.paris.lutece.portal.service.security.SecurityTokenService;
import fr.paris.lutece.portal.service.template.AppTemplateService;
import fr.paris.lutece.portal.service.upload.MultipartItem;
import fr.paris.lutece.portal.service.util.AppException;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import fr.paris.lutece.portal.service.util.AppPathService;
import fr.paris.lutece.portal.service.util.AppPropertiesService;
import fr.paris.lutece.portal.util.mvc.admin.annotations.Controller;
import fr.paris.lutece.portal.web.cdi.mvc.Models;
import fr.paris.lutece.portal.util.mvc.commons.annotations.Action;
import fr.paris.lutece.portal.util.mvc.commons.annotations.View;
import fr.paris.lutece.portal.web.LocalVariables;
import fr.paris.lutece.portal.web.upload.MultipartHttpServletRequest;
import fr.paris.lutece.portal.web.util.LocalizedPaginator;
import fr.paris.lutece.util.ReferenceList;
import fr.paris.lutece.util.file.FileUtil;
import fr.paris.lutece.util.html.AbstractPaginator;
import fr.paris.lutece.util.html.HtmlTemplate;
import fr.paris.lutece.util.url.UrlItem;

/**
 * This class provides the user interface to manage Form features ( manage, create, modify, remove )
 */
@SessionScoped
@Named
@Controller( controllerJsp = "ManageSteps.jsp", controllerPath = "jsp/admin/plugins/forms/", right = "FORMS_MANAGEMENT", securityTokenEnabled=true )
public class FormStepJspBean extends AbstractJspBean
{
    private static final Logger LOGGER = LogManager.getLogger( );

    private static final long serialVersionUID = 7515975782241863390L;

    private static final String EMPTY_STRING = "";

    // Templates
    private static final String TEMPLATE_MANAGE_STEPS = "/admin/plugins/forms/manage_steps.html";
    private static final String TEMPLATE_CREATE_STEP = "/admin/plugins/forms/create_step.html";
    private static final String TEMPLATE_MODIFY_STEP = "/admin/plugins/forms/modify_step.html";
    private static final String TEMPLATE_GRAPHICAL_VIEW = "/admin/plugins/forms/graphic_view.html";

    // Parameters
    private static final String PARAMETER_PAGE_INDEX = "page_index";
    private static final String PARAMETER_PREVIOUS_STEP = "previousStep";
    private static final String PARAMETER_MULTI_STEP = "multiStep";
    private static final String PARAMETER_JSON_FILE = "json_file";
    private static final String PARAMETER_ID_TEMPLATE = "id_template";

    // Properties for page titles
    private static final String PROPERTY_PAGE_TITLE_MODIFY_STEP = "forms.modify_step.pageTitle";
    private static final String PROPERTY_PAGE_TITLE_CREATE_STEP = "forms.create_step.pageTitle";

    // Markers
    private static final String MARK_STEP_LIST = "step_list";
    private static final String MARK_IS_NOT_FIRST_STEP = "isNotFirstStep";
    private static final String MARK_PAGINATOR = "paginator";
    private static final String MARK_NB_ITEMS_PER_PAGE = "nb_items_per_page";
    private static final String MARK_LOCALE = "locale";
    private static final String MARK_TEMPLATE_PROVIDER = "template_provider";
    private static final String MARK_TRANSITIONS = "transition_list";
    private static final String MARK_MDGRAPH = "mdgraph";

    // Properties
    private static final String PROPERTY_ITEM_PER_PAGE = "forms.itemsPerPage";

    // Messages
    private static final String MESSAGE_CONFIRM_REMOVE_STEP = "forms.message.confirmRemoveStep";
    private static final String MESSAGE_CONFIRM_REMOVE_STEP_ACTIVE_FORM = "forms.message.confirmRemoveStepActiveForm";

    // Validations
    private static final String STEP_VALIDATION_ATTRIBUTES_PREFIX = "forms.model.entity.step.attribute.";

    // Views
    private static final String VIEW_MANAGE_STEPS = "manageSteps";
    private static final String VIEW_CREATE_STEP = "createStep";
    private static final String VIEW_MODIFY_STEP = "modifyStep";
    private static final String VIEW_CONFIRM_REMOVE_STEP = "confirmRemoveStep";
    private static final String VIEW_GRAPHICAL_VIEW = "graphicView";

    // Actions
    private static final String ACTION_CREATE_STEP = "createStep";
    public static final String ACTION_MODIFY_STEP = "modifyStep";
    private static final String ACTION_REMOVE_STEP = "removeStep";
    private static final String ACTION_DUPLICATE_STEP = "duplicateStep";
    private static final String ACTION_EXPORT_STEP = "doExportJson";
    private static final String ACTION_IMPORT_STEP = "doImportJson";
    private static final String ACTION_IMPORT_TEMPLATE = "doImportTemplate";

    // Infos
    private static final String INFO_STEP_CREATED = "forms.info.step.created";
    private static final String INFO_STEP_UPDATED = "forms.info.step.updated";
    private static final String INFO_STEP_REMOVED = "forms.info.step.removed";
    private static final String INFO_STEP_COPIED = "forms.info.step.copied";

    // Errors
    private static final String ERROR_STEP_NOT_UPDATED = "forms.error.form.notUpdated";
    private static final String ERROR_STEP_NOT_COPIED = "forms.error.step.not.copied";
    private static final String ERROR_STEP_NOT_IMPORTED = "forms.error.step.not.imported";
    private static final String ERROR_STEP_IMPORT_FAILED = "forms.error.step.import.failed";
    private static final String ERROR_NO_FINAL_STEP = "forms.error.step.missing.final";
    private static final String ERROR_NO_INIT_STEP = "forms.error.step.missing.initial";
    private static final String ERROR_SINGLE_STEP = "forms.error.step.locked.initial";
    private static final String ERROR_REMOVE_FINAL_STEP = "forms.error.step.remove.lastFinal";
    private static final String ERROR_REMOVE_INITIAL_STEP = "forms.error.step.remove.initial";

    // Others
    @Inject
    private FormService _formService;
    @Inject
    private StepService _stepService;
    @Inject
    private SecurityTokenService _securityTokenService;
    @Inject
    private FormGraphExportService _formGraphExportService;
    @Inject
    private FormJsonService _formJsonService;

    // Session variable to store working values
    private Form _form;
    private Step _step;

    // the fields of a step its creation and modification screens edit: never its identifier nor its form
    private static final Set<String> STEP_EDITABLE_FIELDS = Set.of( "title", "description", "initial", "final", "titleDisplayed", "layout" );

    private final int _nDefaultItemsPerPage = AppPropertiesService.getPropertyInt( PROPERTY_ITEM_PER_PAGE, 50 );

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
     * @throws AccessDeniedException
     *             Access denied is user isnt authorized by RBAC
     */
    @View( value = VIEW_MANAGE_STEPS, defaultView = true )
    public String getManageSteps( HttpServletRequest request ) throws AccessDeniedException
    {
        int nIdForm = -1;
        try
        {
            nIdForm = Integer.parseInt( request.getParameter( FormsConstants.PARAMETER_ID_FORM ) );
        }
        catch( NumberFormatException ne )
        {
            LOGGER.debug( "The id of the request is not a number" );
            return redirectToViewManageForm( request );

        }

        checkUserPermission( Form.RESOURCE_TYPE, String.valueOf( nIdForm ), FormsResourceIdService.PERMISSION_MODIFY, request, null );
        checkWorkgroupPermission(nIdForm, request);

        Form formParent = FormHome.findByPrimaryKey( nIdForm );
        // No step being edited: the next creation starts from a new step (see getCreateStep)
        _step = null;

        Models model = getRequestModel( );
        model.put( FormsConstants.MARK_FORM, formParent );

        _strCurrentPageIndex = AbstractPaginator.getPageIndex( request, AbstractPaginator.PARAMETER_PAGE_INDEX, _strCurrentPageIndex );
        _nItemsPerPage = AbstractPaginator.getItemsPerPage( request, AbstractPaginator.PARAMETER_ITEMS_PER_PAGE, _nItemsPerPage, _nDefaultItemsPerPage );

        List<Step> listSteps = StepHome.getStepsListByForm( nIdForm );
        List<Transition> listTransitions = TransitionHome.getTransitionsListFromForm( nIdForm );

        for ( Transition transition : listTransitions )
        {
            transition.setConditional(
                    CollectionUtils.isNotEmpty( ControlHome.getControlByControlTargetAndType( transition.getId( ), ControlType.TRANSITION ) ) );
        }

        listSteps = FormsUtils.sortStepsWithTransitions( listSteps, listTransitions );

        LocalizedPaginator<Step> paginator = new LocalizedPaginator<>( listSteps, _nItemsPerPage, getJspManageSteps( request ), PARAMETER_PAGE_INDEX,
                _strCurrentPageIndex, getLocale( ) );

        validateInitialFinal( listSteps );

        model.put( MARK_PAGINATOR, paginator );
        model.put( MARK_TRANSITIONS, listTransitions );
        model.put( MARK_NB_ITEMS_PER_PAGE, EMPTY_STRING + _nItemsPerPage );
        model.put( FormsConstants.MARK_FORM, formParent );
        model.put( MARK_STEP_LIST, paginator.getPageItems( ) );
        model.put( MARK_LOCALE, request.getLocale( ) );
        model.put( MARK_TEMPLATE_PROVIDER, _stepService.getStepTemplateProvider( ) );
        model.put( SecurityTokenService.MARK_TOKEN, _securityTokenService.getToken( request, ACTION_CREATE_STEP ) );
        // The links of the steps between them (AJAX) call the creation of a transition of FormTransitionJspBean
        putLinkTokens( request, model, ACTION_DUPLICATE_STEP, FormTransitionJspBean.ACTION_CREATE_TRANSITION );
        model.put( FormsConstants.MARK_PROD_URL, AppPathService.getProdUrl( request ) );

        setPageTitleProperty( EMPTY_STRING );

        Locale locale = getLocale( );
        HtmlTemplate templateList = getTemplateWithPageToken( TEMPLATE_MANAGE_STEPS, locale, request );

        return getAdminPage( templateList.getHtml( ) );
    }

    /**
     * Build the graphical View
     * 
     * @param request
     *            The HTTP request
     * @return The page
     * @throws AccessDeniedException
     *             Access denied is user isnt authorized by RBAC
     */
    @View( value = VIEW_GRAPHICAL_VIEW )
    public String getGraphicalView( HttpServletRequest request ) throws AccessDeniedException
    {
	int nIdForm = -1;
        try
        {
            nIdForm = Integer.parseInt( request.getParameter( FormsConstants.PARAMETER_ID_FORM ) );
        }
        catch( NumberFormatException ne )
        {
            LOGGER.debug( "The id of the request is not a number" );
            return redirectToViewManageForm( request );

        }

        checkUserPermission( Form.RESOURCE_TYPE, String.valueOf( nIdForm ), FormsResourceIdService.PERMISSION_MODIFY, request, null );
        checkWorkgroupPermission(nIdForm, request);

        Form form = FormHome.findByPrimaryKey( nIdForm );
        // No step being edited: the next creation starts from a new step (see getCreateStep)
        _step = null;

        Models model = getRequestModel( );
        model.put( FormsConstants.MARK_FORM, form );
        
        model.put( MARK_MDGRAPH, _formGraphExportService.generate( form, AppPathService.getBaseUrl( request ) ) );
        
        HtmlTemplate template = getTemplateWithPageToken( TEMPLATE_GRAPHICAL_VIEW, getLocale( ), request );

        return getAdminPage( template.getHtml( ) );
    }
    
    
    /**
     * Returns the form to create a step
     *
     * @param request
     *            The Http request
     * @return the html code of the step form
     */
    @View( VIEW_CREATE_STEP )
    public String getCreateStep( HttpServletRequest request )
    {
        int nIdForm = -1;
        try
        {
            nIdForm = Integer.parseInt( request.getParameter( FormsConstants.PARAMETER_ID_FORM ) );
        }
        catch( NumberFormatException ne )
        {
            LOGGER.debug( "The id of the request is not a number" );

            return redirectToViewManageForm( request );
        }

        // New step unless the creation form is displayed again with the values already posted (validation error); a step
        // left by the modification of another step is not reused
        boolean bNewStep = ( _step == null || _step.getId( ) != 0 );
        _step = bNewStep ? new Step( ) : _step;
        _step.setIdForm( nIdForm );
        if ( StepHome.getInitialStep( nIdForm ) == null )
        {
            _step.setInitial( true );
            if ( bNewStep )
            {
                // First step: a single step form by default, unchecking "final" starts a multi-step form
                _step.setFinal( true );
            }
        }

        Models model = getRequestModel( );
        model.put( FormsConstants.MARK_STEP, _step );
        model.put( MARK_LOCALE, request.getLocale( ).getLanguage( ) );

        ReferenceList stepRefList = new ReferenceList( );
        stepRefList.addItem( -1, "" );

        List<Step> stepList = StepHome.getStepsListByForm( nIdForm );
        for ( Step step : stepList )
        {
            if ( !step.isFinal( ) )
            {
                stepRefList.addItem( step.getId( ), step.getTitle( ) );
            }
        }
        model.put( MARK_IS_NOT_FIRST_STEP, stepList.size( ) > 0 );
        model.put( MARK_STEP_LIST, stepRefList );
        return getPage( PROPERTY_PAGE_TITLE_CREATE_STEP, TEMPLATE_CREATE_STEP );
    }

    /**
     * Process the data capture form of a new step
     *
     * @param request
     *            The Http Request
     * @return The Jsp URL of the process result
     * @throws AccessDeniedException
     */
    @Action( ACTION_CREATE_STEP )
    public String doCreateStep( HttpServletRequest request ) throws AccessDeniedException
    {
        if ( _step == null || _step.getId( ) != 0 )
        {
            _step = new Step( );
        }
        populateEditable( _step, request, STEP_EDITABLE_FIELDS );
        _step.setIdForm( NumberUtils.toInt( request.getParameter( FormsConstants.PARAMETER_ID_FORM ), NumberUtils.INTEGER_MINUS_ONE ) );
        _step.setLayout( FormLayout.normalize( _step.getLayout( ) ) );

        if ( !validateStep( _step ) )
        {
            return redirect( request, VIEW_CREATE_STEP, FormsConstants.PARAMETER_ID_FORM, _step.getIdForm( ) );
        }

        Step initialStep = StepHome.getInitialStep( _step.getIdForm( ) );
        String strMultiStep = request.getParameter( PARAMETER_MULTI_STEP );
        int multiStep = NumberUtils.toInt( strMultiStep, 0 );

        // Cas 1 : première étape + case cochée → formulaire multi-étapes
        if( multiStep == 1 )
        {
            _step.setInitial( true );
            _step.setFinal( false );

        }
        // Cas 2 : première étape (aucune étape initiale existante) : elle est initiale, et finale si la case est cochée.
        // La case "multi-étapes" a disparu du gabarit : forcer l'étape finale empêchait de créer un formulaire multi-étapes
        // (aucune liaison ne peut partir d'une étape finale).
        else if ( initialStep == null )
        {
            _step.setInitial( true );
        }

        List<Step> finalsStepsList = StepHome.getFinalsStep( _step.getIdForm( ) );
        if ( !_step.isFinal( ) && ( finalsStepsList == null ||  finalsStepsList.isEmpty( ) ) )
        {
            addWarning( ERROR_NO_FINAL_STEP, getLocale( ) );
        }

        checkUserPermission( Form.RESOURCE_TYPE, String.valueOf( _step.getIdForm( ) ), FormsResourceIdService.PERMISSION_MODIFY, request, null );
        checkWorkgroupPermission(_step.getIdForm( ), request);

        if ( initialStep != null && _step.isInitial( ) )
        {
            initialStep.setInitial( false );
            StepHome.update( initialStep );
        }

        StepHome.create( _step );
        _formService.removeBackupsByForm( _step.getIdForm( ) );
        logAdminAction( AccessLoggerConstants.EVENT_TYPE_CREATE, "forms.createStep", Map.of( "id_form", _step.getIdForm( ), "id_step", _step.getId( ) ) );
        addInfo( INFO_STEP_CREATED, getLocale( ) );

        // The previous step must be a step of the same form
        int previousStep = NumberUtils.toInt( request.getParameter( PARAMETER_PREVIOUS_STEP ), NumberUtils.INTEGER_MINUS_ONE );
        Step stepPrevious = ( previousStep != NumberUtils.INTEGER_MINUS_ONE ) ? StepHome.findByPrimaryKey( previousStep ) : null;
        if ( stepPrevious != null && stepPrevious.getIdForm( ) == _step.getIdForm( ) )
        {
            Transition transition = new Transition( );
            transition.setFromStep( previousStep );
            transition.setNextStep( _step.getId( ) );
            TransitionHome.create( transition );
        }

        return redirect( request, VIEW_MANAGE_STEPS, FormsConstants.MARK_ID_FORM, _step.getIdForm( ) );
    }

    /**
     * Manages the removal form of a step whose identifier is in the http request
     *
     * @param request
     *            The Http request
     * @return the html code to confirm
     */
    @View( value = VIEW_CONFIRM_REMOVE_STEP, securityTokenAction = ACTION_REMOVE_STEP )
    public String getConfirmRemoveStep( HttpServletRequest request ) throws AccessDeniedException
    {
        int nId = -1;

        try
        {
            nId = Integer.parseInt( request.getParameter( FormsConstants.PARAMETER_ID_STEP ) );
        }
        catch( NumberFormatException ne )
        {
            LOGGER.debug( "The id of the request is not a number" );

            return redirectToViewManageForm( request );
        }

        _step = StepHome.findByPrimaryKey( nId );

        _form = FormHome.findByPrimaryKey( _step.getIdForm( ) );
        checkWorkgroupPermission( _step.getIdForm( ), request );

        if ( _step.isInitial() )
        {
            return redirect( request, AdminMessageService.getMessageUrl( request, ERROR_REMOVE_INITIAL_STEP, AdminMessage.TYPE_STOP ) );
        }

        String strConfirmRemoveMessage = MESSAGE_CONFIRM_REMOVE_STEP;

        if ( _form != null && _form.isActive( ) )
        {
            strConfirmRemoveMessage = MESSAGE_CONFIRM_REMOVE_STEP_ACTIVE_FORM;
        }

        UrlItem url = new UrlItem( getActionUrl( ACTION_REMOVE_STEP ) );
        url.addParameter( FormsConstants.PARAMETER_ID_STEP, nId );

        String strMessageUrl = AdminMessageService.getMessageUrl( request, strConfirmRemoveMessage,
                new Object[ ] { _step.getTitle( ) }, url.getUrl( ), AdminMessage.TYPE_CONFIRMATION );

        return redirect( request, strMessageUrl );

    }

    /**
     * Manages the copy of a step whose identifier is in the http request
     *
     * @param request
     *            The Http request
     * @return the html code to confirm
     * @throws AccessDeniedException
     */
    @Action( ACTION_DUPLICATE_STEP )
    public String doDuplicateStep( HttpServletRequest request ) throws AccessDeniedException
    {
        int nIdStep = -1;

        try
        {
            nIdStep = Integer.parseInt( request.getParameter( FormsConstants.PARAMETER_ID_STEP ) );
        }
        catch( NumberFormatException ne )
        {
            LOGGER.debug( "The id of the request is not a number" );
            return redirectToViewManageForm( request );
        }

        int nIdForm = -1;
        if ( nIdStep != -1 )
        {
            _step = StepHome.findByPrimaryKey( nIdStep );

            if ( _step != null )
            {
                nIdForm = _step.getIdForm( );
                checkUserPermission( Form.RESOURCE_TYPE, String.valueOf( nIdForm ), FormsResourceIdService.PERMISSION_MODIFY, request, ACTION_CREATE_STEP );
                checkWorkgroupPermission(nIdForm, request);

                try
                {
                    String json = _formJsonService.jsonExportStep( nIdForm, nIdStep );
                    ImportReport report = new ImportReport( getLocale( ) );
                    _formJsonService.jsonImportStep( nIdForm, json, report );
                    logAdminAction( AccessLoggerConstants.EVENT_TYPE_CREATE, "forms.copyStep", Map.of( "id_form", nIdForm, "id_step_source", nIdStep ) );
                    addInfo( INFO_STEP_COPIED, getLocale( ) );
                    report.getMessages( ).forEach( this::addWarning );
                }
                catch( JsonProcessingException | FormJsonImportException e )
                {
                    LOGGER.error( "Forms : the step {} could not be copied", nIdStep, e );
                    addError( ERROR_STEP_NOT_COPIED, getLocale( ) );
                }
                catch( AppException e )
                {
                    // the copy is rolled back as a whole; the stack trace is already logged by AppException
                    LOGGER.error( "Forms : the step {} could not be copied, nothing has been saved: {}", nIdStep, e.getMessage( ) );
                    addError( ERROR_STEP_NOT_COPIED, getLocale( ) );
                }
            }
        }
        return redirect( request, VIEW_MANAGE_STEPS, FormsConstants.PARAMETER_ID_FORM, nIdForm );
    }

    /**
     * Handles the removal of a step
     *
     * @param request
     *            The Http request
     * @return the jsp URL to display the form to manage forms
     * @throws AccessDeniedException
     */
    @Action( ACTION_REMOVE_STEP )
    public String doRemoveStep( HttpServletRequest request ) throws AccessDeniedException
    {
        int nIdStep = NumberUtils.toInt( request.getParameter( FormsConstants.PARAMETER_ID_STEP ), FormsConstants.DEFAULT_ID_VALUE );

        if ( nIdStep == -1 )
        {
            return redirectToViewManageForm( request );
        }

        if ( _step == null || _step.getId( ) != nIdStep )
        {
            _step = StepHome.findByPrimaryKey( nIdStep );
        }

        int nIdForm = -1;

        if ( _step != null )
        {
            nIdForm = _step.getIdForm( );
        }
        checkUserPermission( Form.RESOURCE_TYPE, String.valueOf( nIdForm ), FormsResourceIdService.PERMISSION_MODIFY, request, null );
        checkWorkgroupPermission(nIdForm, request);

        Form form = FormHome.findByPrimaryKey( nIdForm );
        if ( form != null && form.isActive( ) && _step.isFinal( ) )
        {
            int others = StepHome.countOtherFinalSteps( nIdForm, nIdStep );
            if ( others == 0 )
            {
                addError( ERROR_REMOVE_FINAL_STEP, getLocale( ) );
                return redirect( request, VIEW_MANAGE_STEPS, FormsConstants.PARAMETER_ID_FORM, nIdForm );
            }
        }

        if ( _step.isInitial() ) {
            addError( ERROR_REMOVE_INITIAL_STEP, getLocale( ) );
            return redirect( request, VIEW_MANAGE_STEPS, FormsConstants.PARAMETER_ID_FORM, _step.getIdForm() );
        }

        _stepService.removeStep( nIdStep );
        FormResponseStepHome.removeByStep( nIdStep );
        _formService.removeBackupsByForm( nIdForm );
        logAdminAction( AccessLoggerConstants.EVENT_TYPE_DELETE, "forms.removeStep", Map.of( "id_form", nIdForm, "id_step", nIdStep ) );

        addInfo( INFO_STEP_REMOVED, getLocale( ) );

        return redirect( request, VIEW_MANAGE_STEPS, FormsConstants.PARAMETER_ID_FORM, nIdForm );
    }

    /**
     * Returns the form to update a step
     *
     * @param request
     *            The Http request
     * @return The HTML form to update info
     */
    @View( VIEW_MODIFY_STEP )
    public String getModifyStep( HttpServletRequest request ) throws AccessDeniedException
    {
        int nIdStep = -1;
        try
        {
            nIdStep = Integer.parseInt( request.getParameter( FormsConstants.PARAMETER_ID_STEP ) );
        }
        catch( NumberFormatException ne )
        {
            LOGGER.debug( "The id of the request is not a number" );

            return redirectView( request, VIEW_MANAGE_STEPS );
        }

        _step = StepHome.findByPrimaryKey( nIdStep );

        if ( _step != null )
        {
            int nIdForm = _step.getIdForm( );

            if ( ( _form == null ) || ( _form.getId( ) != nIdForm ) )
            {
                _form = FormHome.findByPrimaryKey( nIdForm );
            }
            checkWorkgroupPermission( nIdForm, request );

            Models model = getRequestModel( );
            model.put( FormsConstants.MARK_STEP, _step );
            model.put( FormsConstants.MARK_FORM, _form );
            model.put( MARK_LOCALE, request.getLocale( ) );

            return getPage( PROPERTY_PAGE_TITLE_MODIFY_STEP, TEMPLATE_MODIFY_STEP );
        }

        return redirectView( request, VIEW_MANAGE_STEPS );

    }

    /**
     * Process the change of a step
     *
     * @param request
     *            The Http request
     * @return The Jsp URL of the process result
     * @throws AccessDeniedException
     */
    @Action( ACTION_MODIFY_STEP )
    public String doModifyStep( HttpServletRequest request ) throws AccessDeniedException
    {
        int nIdStep = -1;
        int nIdForm = -1;

        try
        {
            nIdForm = Integer.parseInt( request.getParameter( FormsConstants.PARAMETER_ID_FORM ) );
            checkUserPermission( Form.RESOURCE_TYPE, String.valueOf( nIdForm ), FormsResourceIdService.PERMISSION_MODIFY, request, null );
            checkWorkgroupPermission(nIdForm, request);
            nIdStep = Integer.parseInt( request.getParameter( FormsConstants.PARAMETER_ID_STEP ) );
        }
        catch( NumberFormatException ne )
        {
            LOGGER.debug( "The id of the request is not a number" );
            addError( ERROR_STEP_NOT_UPDATED, getLocale( ) );
            return redirect( request, VIEW_MANAGE_STEPS, FormsConstants.PARAMETER_ID_FORM, nIdForm );
        }

        _step = StepHome.findByPrimaryKey( nIdStep );

        if ( _step == null )
        {
            addError( ERROR_STEP_NOT_UPDATED, getLocale( ) );
            return redirect( request, VIEW_MANAGE_STEPS, FormsConstants.PARAMETER_ID_FORM, nIdForm );
        }

        if ( _step.getIdForm() != nIdForm )
        {
            addError( ERROR_STEP_NOT_UPDATED, getLocale( ) );
            return redirect( request, VIEW_MANAGE_STEPS, FormsConstants.PARAMETER_ID_FORM, nIdForm );
        }

        final boolean wasInitial = _step.isInitial( );
        final int stepsCount = StepHome.getStepsListByForm( nIdForm ).size( );

        populateEditable( _step, request, STEP_EDITABLE_FIELDS );
        _step.setLayout( FormLayout.normalize( _step.getLayout( ) ) );

        if ( stepsCount == 1 && wasInitial && !_step.isInitial( ) )
        {
            addError( ERROR_SINGLE_STEP, getLocale( ) );
            return redirect( request, VIEW_MODIFY_STEP, FormsConstants.PARAMETER_ID_STEP, _step.getId( ) );
        }

        Step initialStep = StepHome.getInitialStep( _step.getIdForm( ) );
        if ( initialStep == null && !_step.isInitial( ) )
        {
            addError( ERROR_NO_INIT_STEP, getLocale( ) );
            return redirect( request, VIEW_MODIFY_STEP, FormsConstants.PARAMETER_ID_STEP, _step.getId( ) );
        }

        List<Step> finalsStepsList = StepHome.getFinalsStep( _step.getIdForm( ) );
        boolean hasOtherFinalStep = finalsStepsList != null && finalsStepsList.stream( ).anyMatch( s -> s.getId( ) != _step.getId( ) );
        if ( !_step.isFinal( ) && !hasOtherFinalStep )
        {
            Form form = FormHome.findByPrimaryKey( nIdForm );
            if ( form != null && form.isActive( ) )
            {
                // An active form without final step could no longer be submitted
                addError( ERROR_NO_FINAL_STEP, getLocale( ) );
                return redirect( request, VIEW_MODIFY_STEP, FormsConstants.PARAMETER_ID_STEP, _step.getId( ) );
            }
            addWarning( ERROR_NO_FINAL_STEP, getLocale( ) );
        }

        if ( !validateStep( _step ) )
        {
            return redirect( request, VIEW_MODIFY_STEP, FormsConstants.PARAMETER_ID_STEP, _step.getId( ) );
        }

        if ( initialStep != null && _step.isInitial( ) )
        {
            initialStep.setInitial( false );
            StepHome.update( initialStep );
        }

        StepHome.update( _step );
        logAdminAction( AccessLoggerConstants.EVENT_TYPE_MODIFY, "forms.modifyStep", Map.of( "id_form", nIdForm, "id_step", nIdStep ) );
        addInfo( INFO_STEP_UPDATED, getLocale( ) );

        return redirect( request, VIEW_MANAGE_STEPS, FormsConstants.PARAMETER_ID_FORM, nIdForm );
    }

    /**
     * Validate the Step field values
     * 
     * @param step
     *            the Step to validate
     * 
     * @return True if the step is valid
     */
    private boolean validateStep( Step step )
    {
        return validateBean( step, STEP_VALIDATION_ATTRIBUTES_PREFIX );

    }

    /**
     * Downloads a step as a JSON file, when reached through the controller (action doExportJson). The response is taken from the request context: the
     * MVC parameter binder only provides the request to the controller methods.
     *
     * @param request
     *            The HTTP request
     * @throws AccessDeniedException
     *             if the user cannot modify the form of the step
     */
    @Action( ACTION_EXPORT_STEP )
    public void doExportJson( HttpServletRequest request ) throws AccessDeniedException
    {
        doExportJson( request, LocalVariables.getResponse( ) );
    }

    /**
     * Downloads a step as a JSON file, for a user allowed to modify its form (RBAC permission and workgroup). Called directly by
     * export/DoExportStepJson.jsp.
     *
     * @param request
     *            The HTTP request
     * @param response
     *            The HTTP response the file is written to
     * @throws AccessDeniedException
     *             if the user cannot modify the form of the step
     */
    public void doExportJson( HttpServletRequest request, HttpServletResponse response ) throws AccessDeniedException
    {
        int nIdStep = -1;
        try
        {
            nIdStep = Integer.parseInt( request.getParameter( FormsConstants.PARAMETER_ID_STEP ) );
        }
        catch( NumberFormatException ne )
        {
            LOGGER.debug( "The id of the request is not a number" );
            return;
        }

        try
        {
            Step step = StepHome.findByPrimaryKey( nIdStep );
            if ( step == null )
            {
                return;
            }
            checkUserPermission( Form.RESOURCE_TYPE, String.valueOf( step.getIdForm( ) ), FormsResourceIdService.PERMISSION_MODIFY, request, null );
            checkWorkgroupPermission( step.getIdForm( ), request );
            String content = _formJsonService.jsonExportStep( step.getIdForm( ), step.getId( ) );
            MVCUtils.addDownloadHeaderToResponse( response, FileUtil.normalizeFileName( step.getTitle( ) ) + ".json", "application/json" );
            ResponseBodyWriter.write( response, content );
            logAdminAction( AccessLoggerConstants.EVENT_TYPE_READ, "forms.exportStep", Map.of( "id_form", step.getIdForm( ), "id_step", nIdStep ) );
        }
        catch( JsonProcessingException e )
        {
            LOGGER.error( "Forms : the step {} could not be exported", nIdStep, e );
            addError( ERROR_STEP_NOT_COPIED, getLocale( ) );
        }
        catch( IOException e )
        {
            // the browser closed the connection
            LOGGER.debug( "Forms : the export of the step {} could not be sent: {}", nIdStep, e.getClass( ).getSimpleName( ) );
            addError( ERROR_STEP_NOT_COPIED, getLocale( ) );
        }
    }

    @Action( value = ACTION_IMPORT_STEP, securityTokenDisabled = true )
    public String doImportJson( HttpServletRequest request ) throws AccessDeniedException
    {
        MultipartHttpServletRequest multipartRequest = (MultipartHttpServletRequest) request;
        MultipartItem fileItem = multipartRequest.getFile( PARAMETER_JSON_FILE );

        int nIdForm = -1;
        try
        {
            nIdForm = NumberUtils.toInt( request.getParameter( FormsConstants.PARAMETER_ID_FORM ), NumberUtils.INTEGER_MINUS_ONE );
            checkUserPermission( Form.RESOURCE_TYPE, String.valueOf( nIdForm ), FormsResourceIdService.PERMISSION_MODIFY, request, ACTION_CREATE_STEP );
            checkWorkgroupPermission(nIdForm, multipartRequest);
            ImportReport report = new ImportReport( getLocale( ) );
            _formJsonService.jsonImportStep( nIdForm, new String( fileItem.get( ), StandardCharsets.UTF_8 ), report );
            logAdminAction( AccessLoggerConstants.EVENT_TYPE_CREATE, "forms.importStep", Map.of( "id_form", nIdForm ) );
            addInfo( INFO_STEP_CREATED, getLocale( ) );
            report.getMessages( ).forEach( this::addWarning );
        }
        catch( JsonProcessingException | FormJsonImportException e )
        {
            // the file comes from the user, who gets a message; the text of the error can quote the file, it is not written
            LOGGER.debug( "Forms : the step could not be imported into the form {}, the file is not valid: {}", nIdForm, e.getClass( ).getSimpleName( ) );
            addError( ERROR_STEP_NOT_IMPORTED, getLocale( ) );
        }
        catch( AppException e )
        {
            // an error of the database (a derived entry type created at the same time by another import, for instance): the import is rolled back as a
            // whole and the stack trace is already logged by AppException
            LOGGER.error( "Forms : the step could not be imported into the form {}, nothing has been saved: {}", nIdForm, e.getMessage( ) );
            addError( ERROR_STEP_IMPORT_FAILED, getLocale( ) );
        }
        return redirect( request, VIEW_MANAGE_STEPS, FormsConstants.PARAMETER_ID_FORM, nIdForm );
    }

    @Action( value = ACTION_IMPORT_TEMPLATE, securityTokenDisabled = true  )
    public String doImportTemplate( HttpServletRequest request ) throws AccessDeniedException
    {

        int nIdForm = NumberUtils.toInt( request.getParameter( FormsConstants.PARAMETER_ID_FORM ), NumberUtils.INTEGER_MINUS_ONE );
        checkUserPermission( Form.RESOURCE_TYPE, String.valueOf( nIdForm ), FormsResourceIdService.PERMISSION_MODIFY, request, ACTION_CREATE_STEP );
        checkWorkgroupPermission(nIdForm, request);
        int nIdTemplate = NumberUtils.toInt( request.getParameter( PARAMETER_ID_TEMPLATE ), NumberUtils.INTEGER_MINUS_ONE );
        StepJsonData template = _stepService.getStepTemplateData( nIdTemplate );
        if ( template != null )
        {
            try
            {
                ImportReport report = new ImportReport( getLocale( ) );
                _formJsonService.jsonImportStep( nIdForm, template, report );
                logAdminAction( AccessLoggerConstants.EVENT_TYPE_CREATE, "forms.importStep", Map.of( "id_form", nIdForm, "id_template", nIdTemplate ) );
                addInfo( INFO_STEP_CREATED, getLocale( ) );
                report.getMessages( ).forEach( this::addWarning );
            }
            catch( FormJsonImportException e )
            {
                LOGGER.error( "Forms : the step template {} could not be imported into the form {}", nIdTemplate, nIdForm, e );
                addError( ERROR_STEP_NOT_IMPORTED, getLocale( ) );
            }
            catch( AppException e )
            {
                // the import is rolled back as a whole; the stack trace is already logged by AppException
                LOGGER.error( "Forms : the step template {} could not be imported into the form {}, nothing has been saved: {}", nIdTemplate, nIdForm,
                        e.getMessage( ) );
                addError( ERROR_STEP_IMPORT_FAILED, getLocale( ) );
            }
        }
        return redirect( request, VIEW_MANAGE_STEPS, FormsConstants.PARAMETER_ID_FORM, nIdForm );
    }

    private void validateInitialFinal( List<Step> steps )
    {
        if ( steps == null || steps.isEmpty( ) )
        {
            addWarning( ERROR_NO_INIT_STEP, getLocale( ) );
            addWarning( ERROR_NO_FINAL_STEP, getLocale( ) );
            return;
        }

        long initCount = steps.stream( ).filter( Objects::nonNull ).filter( Step::isInitial ).count( );

        long finalCount = steps.stream( ).filter( Objects::nonNull ).filter( Step::isFinal ).count( );

        if ( initCount == 0 )
        {
            addWarning( ERROR_NO_INIT_STEP, getLocale( ) );
        }

        if ( finalCount == 0 )
        {
            addWarning( ERROR_NO_FINAL_STEP, getLocale( ) );
        }
    }
}
