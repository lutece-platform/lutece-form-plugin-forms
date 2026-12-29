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

import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Set;
import java.util.stream.Collectors;

import jakarta.enterprise.context.SessionScoped;
import jakarta.inject.Inject;
import jakarta.inject.Named;
import jakarta.servlet.http.HttpServletRequest;

import org.apache.commons.collections.CollectionUtils;
import org.apache.commons.collections.MapUtils;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.math.NumberUtils;

import fr.paris.lutece.api.user.User;
import fr.paris.lutece.plugins.forms.service.workflow.IFormWorkflowService;
import fr.paris.lutece.plugins.forms.business.Form;
import fr.paris.lutece.plugins.forms.business.FormHome;
import fr.paris.lutece.plugins.forms.business.FormQuestionResponseHome;
import fr.paris.lutece.plugins.forms.business.FormResponse;
import fr.paris.lutece.plugins.forms.business.FormResponseHome;
import fr.paris.lutece.plugins.forms.business.FormResponseStep;
import fr.paris.lutece.plugins.forms.business.Step;
import fr.paris.lutece.plugins.forms.business.StepHome;
import fr.paris.lutece.plugins.forms.business.TransitionHome;
import fr.paris.lutece.plugins.forms.service.FormsResourceIdService;
import fr.paris.lutece.plugins.forms.service.IFormsMultiviewAuthorizationService;
import fr.paris.lutece.plugins.forms.service.upload.FormsAsynchronousUploadHandler;
import fr.paris.lutece.plugins.forms.util.FormsConstants;
import fr.paris.lutece.plugins.forms.web.StepDisplayTree;
import fr.paris.lutece.plugins.forms.web.entrytype.DisplayType;
import fr.paris.lutece.plugins.forms.web.form.response.view.FormResponseViewModelProcessorFactory;
import fr.paris.lutece.plugins.forms.web.form.response.view.IFormResponseViewModelProcessor;
import fr.paris.lutece.plugins.workflowcore.business.state.State;
import fr.paris.lutece.plugins.workflowcore.exception.ResourceWorkflowLockedException;
import fr.paris.lutece.portal.business.user.AdminUser;
import fr.paris.lutece.portal.business.user.AdminUserHome;
import fr.paris.lutece.portal.service.admin.AccessDeniedException;
import fr.paris.lutece.portal.service.admin.AdminUserService;
import fr.paris.lutece.portal.service.rbac.RBACService;
import fr.paris.lutece.portal.service.util.AppException;
import fr.paris.lutece.portal.service.message.AdminMessage;
import fr.paris.lutece.portal.service.message.AdminMessageService;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import fr.paris.lutece.portal.service.workflow.WorkflowService;
import fr.paris.lutece.portal.util.mvc.admin.annotations.Controller;
import fr.paris.lutece.portal.web.cdi.mvc.Models;
import fr.paris.lutece.portal.util.mvc.commons.annotations.Action;
import fr.paris.lutece.portal.util.mvc.commons.annotations.View;
import fr.paris.lutece.portal.util.mvc.utils.MVCUtils;
import fr.paris.lutece.portal.service.template.HtmlMarkup;
import fr.paris.lutece.util.ReferenceItem;
import fr.paris.lutece.util.ReferenceList;
import fr.paris.lutece.util.url.UrlItem;

/**
 * Jsp Bean associated to the page which display the details of a form response
 */
@SessionScoped
@Named
@Controller( controllerJsp = "ManageDirectoryFormResponseDetails.jsp", controllerPath = "jsp/admin/plugins/forms/", right = "FORMS_MULTIVIEW", securityTokenEnabled=true )
public class MultiviewFormResponseDetailsJspBean extends AbstractJspBean
{
    private static final Logger LOGGER = LogManager.getLogger( );
    // Rights
    public static final String RIGHT_FORMS_MULTIVIEW = "FORMS_MULTIVIEW";

    // JSP path
    public static final String CONTROLLER_JSP_NAME_WITH_PATH = "jsp/admin/plugins/forms/ManageDirectoryFormResponseDetails.jsp";

    // Generated serial UID
    private static final long serialVersionUID = 3673744119212180461L;

    // Templates
    private static final String TEMPLATE_VIEW_FORM_RESPONSE = "admin/plugins/forms/multiview/view_form_response.html";
    private static final String TEMPLATE_FORM_RESPONSE_HISTORY = "admin/plugins/forms/multiview/form_response_history.html";
    private static final String TEMPLATE_TASK_FORM = "admin/plugins/forms/multiview/task_form_workflow.html";

    // Views
    private static final String VIEW_FORM_RESPONSE_DETAILS = "view_form_response_details";
    private static final String VIEW_TASKS_FORM = "view_tasksForm";

    // Actions
    private static final String ACTION_PROCESS_ACTION = "doProcessAction";
    private static final String ACTION_SAVE_TASK_FORM = "doSaveTaskForm";
    private static final String ACTION_CANCEL_TASK_FORM = "doCancelTaskForm";

    // Parameters
    private static final String PARAMETER_ID_FORM_RESPONSE = "id_form_response";
    private static final String PARAMETER_BACK_FROM_ACTION = "back_form_action";
    private static final String PARAMETER_ID_ACTION = "id_action";

    // Marks
    private static final String MARK_LIST_FILTER_VALUES = "list_filter_values";
    private static final String MARK_FORM = "form";
    private static final String MARK_FORM_RESPONSE = "form_response";
    private static final String MARK_ID_FORM_RESPONSE = "id_form_response";
    private static final String MARK_ID_ACTION = "id_action";
    private static final String MARK_TASK_FORM = "tasks_form";
    private static final String MARK_LIST_MULTIVIEW_STEP_DISPLAY = "list_multiview_step_display";
    private static final String MARK_MAP_MULTIVIEW_STEP_REF_LIST = "map_multiview_step_ref_list";
    private static final String MARK_RESOURCE_ACTIONS = "resource_actions";
    private static final String MARK_RESOURCE_HISTORY = "resource_history";
    private static final String MARK_HISTORY_WORKFLOW_ENABLED = "history_workflow";
    private static final String MARK_WORKFLOW_STATE = "workflow_state";
    private static final String MARK_WORKFLOW_ACTION_LIST = "workflow_action_list";
    private static final String MARK_ADMIN_DEPOSITARY = "admin_depositary";

    // Messages
    private static final String MESSAGE_ACCESS_DENIED = "Acces denied";
    private static final String MESSAGE_FORM_RESPONSE_NOT_FOUND = "forms.message.error.formResponse.notFound";
    private static final String MESSAGE_MULTIVIEW_FORM_RESPONSE_TITLE = "forms.multiviewForms.pageTitle";
    private static final String MESSAGE_ACTION_ERROR = "forms.multiviewForms.action.error";
    private static final String MESSAGE_ACTION_LOCKED = "forms.multiviewForms.action.locked";

    // Variables
    private Map<String, String> _mapFilterValues = new LinkedHashMap<>( );
    @Inject
    private IFormsMultiviewAuthorizationService _formsMultiviewAuthorizationService;
    @Inject
    private WorkflowService _workflowService;
    @Inject
    private IFormWorkflowService _formWorkflowService;
    @Inject
    private FormsAsynchronousUploadHandler _formsAsynchronousUploadHandler;

    /**
     * Return the page with the details of a form response
     * 
     * @param request
     *            The request used the retrieve the values of the selected parameters
     * @return the page with the details of the form response
     * @throws AccessDeniedException
     *             if the user is not authorize to access the details of the form response
     */
    @View( value = VIEW_FORM_RESPONSE_DETAILS, defaultView = true )
    public String getResponseDetails( HttpServletRequest request ) throws AccessDeniedException
    {
        String strIdFormResponse = request.getParameter( PARAMETER_ID_FORM_RESPONSE );
        int nIdFormResponse = NumberUtils.toInt( strIdFormResponse, NumberUtils.INTEGER_MINUS_ONE );
        FormResponse formResponse = FormResponseHome.findByPrimaryKey( nIdFormResponse );
        if ( formResponse == null )
        {
            // An unknown or removed response: a message, not an access refusal
            return redirect( request, AdminMessageService.getMessageUrl( request, MESSAGE_FORM_RESPONSE_NOT_FOUND, AdminMessage.TYPE_STOP ) );
        }

        if ( FormResponse.STATUS_DELETING == formResponse.getStatus( ) )
        {
        	return redirectToResponseList( request );
        }

        checkUserAuthorizedOnFormResponse( request, formResponse );

        // Build the base model for the page of the details of a FormResponse
        Models model = buildFormResponseDetailsModel( request, formResponse );
        putLinkTokens( request, model, ACTION_PROCESS_ACTION );

        // Build the model of all ModelProcessors
        FormResponseViewModelProcessorFactory formResponseViewModelProcessorFactory = new FormResponseViewModelProcessorFactory( );
        List<IFormResponseViewModelProcessor> listFormResponseViewModelProcesor = formResponseViewModelProcessorFactory
                .buildFormResponseViewModelProcessorList( );
        if ( !CollectionUtils.isEmpty( listFormResponseViewModelProcesor ) )
        {
            Locale locale = getLocale( );
            // The processors work on a map (public extension point): they get a copy of the model, their entries are put back in it
            Map<String, Object> mapProcessorsModel = new HashMap<>( model.asMap( ) );
            for ( IFormResponseViewModelProcessor formResponseViewModelProcessor : listFormResponseViewModelProcesor )
            {
                formResponseViewModelProcessor.populateModel( request, mapProcessorsModel, nIdFormResponse, locale );
            }
            mapProcessorsModel.forEach( model::put );
        }

        // Fill the map which store the values of all filters and search previously selected if we are not coming from an action
        if ( request.getParameter( PARAMETER_BACK_FROM_ACTION ) == null )
        {
            _mapFilterValues = fillFilterMapValues( request );
        }
        populateModelWithFilterValues( _mapFilterValues, model );

        return getPage( MESSAGE_MULTIVIEW_FORM_RESPONSE_TITLE, TEMPLATE_VIEW_FORM_RESPONSE );
    }

    /**
     * Build the model of the page which display the details of a FormResponse
     * 
     * @param request
     *            the HttpServletRequest
     * @param formResponse
     *            The FormResponse on which the model must be built
     * @return the model associate for the details of the given FormResponse
     */
    private Models buildFormResponseDetailsModel( HttpServletRequest request, FormResponse formResponse )
    {
        Form form = FormHome.findByPrimaryKey( formResponse.getFormId( ) );

        Models mapFormResponseDetailsModel = getRequestModel( );
        mapFormResponseDetailsModel.put( MARK_FORM_RESPONSE, formResponse );
        mapFormResponseDetailsModel.put( MARK_FORM, form );

        Map<Integer, Step> mapSteps = new HashMap<>( );
        List<Integer> listStepsOfForm = StepHome.getIdStepsListByForm( form.getId( ) );
        List<FormResponseStep> listFormResponseStep = formResponse.getSteps( );
        List<Integer> listStepsOrdered = new ArrayList<>( );

        for ( FormResponseStep formResponseStep : listFormResponseStep )
        {
            listStepsOrdered.add( formResponseStep.getStep( ).getId( ) );
        }

        // Add the steps that are editable but not in the actuel form response flow
        for ( Integer idStepForm : listStepsOfForm )
        {
            if ( !listStepsOrdered.contains( idStepForm ) && TransitionHome.getTransitionsListFromStep( idStepForm ).isEmpty( ) )
            {
                listStepsOrdered.add( idStepForm );
            }
        }

        List<Step> listSteps = listStepsOrdered.stream( ).map( StepHome::findByPrimaryKey ).collect( Collectors.toList( ) );
        List<String> listStepDisplayTree = buildFormStepDisplayTreeList( request, listSteps, formResponse );
        listSteps.stream( ).forEach( step -> mapSteps.put( step.getId( ), step ) );

        mapFormResponseDetailsModel.put( MARK_LIST_MULTIVIEW_STEP_DISPLAY, HtmlMarkup.ofAll( listStepDisplayTree ) );
        mapFormResponseDetailsModel.put( MARK_MAP_MULTIVIEW_STEP_REF_LIST, mapSteps );

        int nIdWorkflow = form.getIdWorkflow( );
        boolean bHistoryEnabled = _workflowService.isAvailable( ) && ( nIdWorkflow != FormsConstants.DEFAULT_ID_VALUE );
        
        if ( formResponse.getAdmin( ) != null )
        {
        	mapFormResponseDetailsModel.put( MARK_ADMIN_DEPOSITARY, AdminUserHome.findUserByLogin( formResponse.getAdmin( ) ) );
        }

        if ( bHistoryEnabled )
        {
            Map<String, Object> resourceActions = new HashMap<>( );

            Collection<fr.paris.lutece.plugins.workflowcore.business.action.Action> lListActions = _workflowService.getActions( formResponse.getId( ),
                    FormResponse.RESOURCE_TYPE, form.getIdWorkflow( ), (User) getUser( ) );
            State state = _workflowService.getState( formResponse.getId( ), FormResponse.RESOURCE_TYPE, form.getIdWorkflow( ), formResponse.getFormId( ) );
            resourceActions.put( MARK_WORKFLOW_STATE, state );
            resourceActions.put( MARK_WORKFLOW_ACTION_LIST, lListActions );

            mapFormResponseDetailsModel.put( MARK_RESOURCE_ACTIONS, resourceActions );
            mapFormResponseDetailsModel.put( MARK_HISTORY_WORKFLOW_ENABLED, bHistoryEnabled );
            mapFormResponseDetailsModel.put( MARK_RESOURCE_HISTORY, HtmlMarkup.of( _workflowService.getDisplayDocumentHistory( formResponse.getId( ), FormResponse.RESOURCE_TYPE, form.getIdWorkflow( ), request, getLocale( ),
                            mapFormResponseDetailsModel.asMap( ), TEMPLATE_FORM_RESPONSE_HISTORY, null ) ) );
        }

        return mapFormResponseDetailsModel;
    }

    /**
     * Return the list of all DisplayTree for the given list of Step
     * 
     * @param request
     *            the request
     * @param listStep
     *            The list of all Step on which the DisplayTree must be build
     * @param formResponse
     *            The form response on which to retrieve the Response objects
     * @return the list of all DisplayTree for the given list of Step
     */
    private List<String> buildFormStepDisplayTreeList( HttpServletRequest request, List<Step> listStep, FormResponse formResponse )
    {
        List<String> listFormDisplayTrees = new ArrayList<>( );

        if ( !CollectionUtils.isEmpty( listStep ) )
        {
            for ( Step step : listStep )
            {
                int nIdStep = step.getId( );

                StepDisplayTree stepDisplayTree = new StepDisplayTree( nIdStep, formResponse );
                listFormDisplayTrees.add(
                        stepDisplayTree.getCompositeHtml( request, FormQuestionResponseHome.getFormQuestionResponseListByFormResponse( formResponse.getId( ) ),
                                getLocale( ), DisplayType.READONLY_BACKOFFICE ) );
            }
        }

        return listFormDisplayTrees;
    }

    /**
     * Fill the map which contains the values of all filters with the data of the request
     * 
     * @param request
     *            The request used to retrieve the values of the parameters of the filters
     * @return the map which associate for each filter parameter its value
     */
    private Map<String, String> fillFilterMapValues( HttpServletRequest request )
    {
        Map<String, String> mapFilterValues = new LinkedHashMap<>( );

        Set<String> setFilterParameterName = new LinkedHashSet<>( );
        Enumeration<String> enumerationParameterName = request.getParameterNames( );

        if ( enumerationParameterName != null )
        {
            List<String> listFilterParameterName = Collections.list( enumerationParameterName );
            setFilterParameterName = listFilterParameterName.stream( )
                    .filter( strParameterName -> strParameterName.startsWith( FormsConstants.PARAMETER_URL_FILTER_PREFIX ) ).collect( Collectors.toSet( ) );
        }

        if ( !CollectionUtils.isEmpty( setFilterParameterName ) )
        {
            for ( String strFilterParameterName : setFilterParameterName )
            {
                mapFilterValues.put( strFilterParameterName.split( FormsConstants.PARAMETER_URL_FILTER_PREFIX ) [1],
                        request.getParameter( strFilterParameterName ) );
            }
        }

        String strSelectedTechnicalCode = request.getParameter( FormsConstants.PARAMETER_SELECTED_PANEL );
        if ( !StringUtils.isBlank( strSelectedTechnicalCode ) )
        {
            mapFilterValues.put( FormsConstants.PARAMETER_CURRENT_SELECTED_PANEL, strSelectedTechnicalCode );
        }

        if ( request.getParameter( FormsConstants.PARAMETER_SORT_COLUMN_POSITION ) != null )
        {
            addSortConfigParameterValues( mapFilterValues, request );
        }

        return mapFilterValues;
    }

    /**
     * Fill the map which contains the values of all filters with informations of the sort to use
     *
     * @param mapFilterValues
     *            The map which contains parameters used to filter and their values
     * @param request
     *            The request to use to retrieve the value of the sort
     */
    private void addSortConfigParameterValues( Map<String, String> mapFilterValues, HttpServletRequest request )
    {
        String strPositionToSort = request.getParameter( FormsConstants.PARAMETER_SORT_COLUMN_POSITION );
        String strAttributeName = request.getParameter( FormsConstants.PARAMETER_SORT_ATTRIBUTE_NAME );
        String strAscSort = request.getParameter( FormsConstants.PARAMETER_SORT_ASC_VALUE );

        mapFilterValues.put( FormsConstants.PARAMETER_SORT_COLUMN_POSITION, strPositionToSort );
        mapFilterValues.put( FormsConstants.PARAMETER_SORT_ATTRIBUTE_NAME, strAttributeName );
        mapFilterValues.put( FormsConstants.PARAMETER_SORT_ASC_VALUE, strAscSort );
    }

    /**
     * Populate the given model with the data associated to the filters from the request
     * 
     * @param mapFilterNameValues
     *            The map which contains the name of all parameters used to filter and their values
     * @param model
     *            The given model to populate
     */
    private void populateModelWithFilterValues( Map<String, String> mapFilterNameValues, Models model )
    {
        if ( !MapUtils.isEmpty( mapFilterNameValues ) )
        {
            ReferenceList referenceListFilterValues = new ReferenceList( );

            for ( Entry<String, String> entryFilterNameValue : mapFilterNameValues.entrySet( ) )
            {
                ReferenceItem referenceItem = new ReferenceItem( );
                referenceItem.setCode( entryFilterNameValue.getKey( ) );
                referenceItem.setName( entryFilterNameValue.getValue( ) );

                referenceListFilterValues.add( referenceItem );
            }

            model.put( MARK_LIST_FILTER_VALUES, referenceListFilterValues );
        }
    }

    /**
     * Check that the user can access the form response: the permission to view the responses of its form, the response among the ones the user can see
     * in the multiview, and the workgroup of its form
     * 
     * @param request
     *            the request
     * @param formResponse
     *            the form response, may be null
     * @throws AccessDeniedException
     *             if the form response does not exist or if the user is not authorized on it
     */
    private void checkUserAuthorizedOnFormResponse( HttpServletRequest request, FormResponse formResponse ) throws AccessDeniedException
    {
        if ( formResponse == null )
        {
            throw new AccessDeniedException( MESSAGE_ACCESS_DENIED );
        }

        boolean bRBACAuthorization = RBACService.isAuthorized( Form.RESOURCE_TYPE, Integer.toString( formResponse.getFormId( ) ),
                FormsResourceIdService.PERMISSION_VIEW_FORM_RESPONSE, (User) getUser( ) );
        boolean bAuthorizedRecord = _formsMultiviewAuthorizationService.isUserAuthorizedOnFormResponse( request, formResponse.getId( ) );

        // If the current user is not part of this Form's workgroup then deny them access to the form's responses
        if ( bAuthorizedRecord )
        {
            int nIdForm = formResponse.getFormId( );
            Form form = FormHome.findByPrimaryKey( nIdForm );
            bAuthorizedRecord = _formsMultiviewAuthorizationService.isUserAuthorizedOnFormResponseWithinWorkgroup( request, form );
        }

        if ( !bRBACAuthorization || !bAuthorizedRecord )
        {
            throw new AccessDeniedException( MESSAGE_ACCESS_DENIED );
        }
    }

    /**
     * Tells whether the user may process the action on the form response: the state of the response, its workgroups, the prerequisites and the
     * permission on the action, as checked when the action is processed. The tasks form of an action is shown only when the action can be processed.
     *
     * @param request
     *            the request
     * @param formResponse
     *            the form response, not null
     * @param nIdAction
     *            the action id
     * @return true if the user may process the action on the form response
     */
    private boolean canProcessAction( HttpServletRequest request, FormResponse formResponse, int nIdAction )
    {
        // the action must also belong to the current workflow of the form: a response keeps its states in the former workflows of its form
        return _workflowService.canProcessAction( formResponse.getId( ), FormResponse.RESOURCE_TYPE, nIdAction, formResponse.getFormId( ), request, false,
                getUser( ) ) && _formWorkflowService.isActionOfFormWorkflow( formResponse, nIdAction, getUser( ) );
    }

    /**
     * Back to the details of the form response, with the message of an action that cannot be processed
     *
     * @param request
     *            the request
     * @param nIdFormResponse
     *            the form response id
     * @return the url of the details of the form response
     */
    private String redirectActionRefused( HttpServletRequest request, int nIdFormResponse )
    {
        addError( MESSAGE_ACTION_ERROR, getLocale( ) );
        return redirect( request, VIEW_FORM_RESPONSE_DETAILS, PARAMETER_ID_FORM_RESPONSE, nIdFormResponse, PARAMETER_BACK_FROM_ACTION, 1 );
    }

    /**
     * Returns the task form associate to the workflow action
     *
     * @param request
     *            The Http request
     * @return The HTML form the task form associate to the workflow action
     * @throws AccessDeniedException
     *             if the user is not authorized on the form response
     */
    @View( value = VIEW_TASKS_FORM, securityTokenAction = ACTION_SAVE_TASK_FORM )
    public String getTaskForm( HttpServletRequest request ) throws AccessDeniedException
    {
        int nIdFormResponse = NumberUtils.toInt( request.getParameter( PARAMETER_ID_FORM_RESPONSE ), NumberUtils.INTEGER_MINUS_ONE );
        int nIdAction = NumberUtils.toInt( request.getParameter( PARAMETER_ID_ACTION ), NumberUtils.INTEGER_MINUS_ONE );

        if ( nIdAction == NumberUtils.INTEGER_MINUS_ONE || nIdFormResponse == NumberUtils.INTEGER_MINUS_ONE )
        {
            return redirectView( request, VIEW_FORM_RESPONSE_DETAILS );
        }

        FormResponse formResponse = FormResponseHome.findByPrimaryKey( nIdFormResponse );
        checkUserAuthorizedOnFormResponse( request, formResponse );

        if ( !canProcessAction( request, formResponse, nIdAction ) )
        {
            return redirectActionRefused( request, nIdFormResponse );
        }

        _formsAsynchronousUploadHandler.removeSessionFiles( request.getSession( ) );

        String strHtmlTasksForm = _workflowService.getDisplayTasksForm( nIdFormResponse, FormResponse.RESOURCE_TYPE, nIdAction, request,
                getLocale( ), null );

        Models model = getRequestModel( );
        model.put( MARK_ID_FORM_RESPONSE, nIdFormResponse );
        model.put( MARK_ID_ACTION, nIdAction );
        model.put( MARK_TASK_FORM, HtmlMarkup.of( strHtmlTasksForm ) );

        return getPage( MESSAGE_MULTIVIEW_FORM_RESPONSE_TITLE, TEMPLATE_TASK_FORM );
    }

    /**
     * Process workflow action on a form Response
     * 
     * @param request
     *            the HttpServletRequest
     * @return the task form if exists, or the FormResponse detail view otherwise.
     * @throws AccessDeniedException
     */
    @Action( value = ACTION_PROCESS_ACTION )
    public String doProcessWorkflowAction( HttpServletRequest request ) throws AccessDeniedException
    {
        // Get parameters from request
        int nIdFormResponse = NumberUtils.toInt( request.getParameter( PARAMETER_ID_FORM_RESPONSE ), NumberUtils.INTEGER_MINUS_ONE );
        int nIdAction = NumberUtils.toInt( request.getParameter( PARAMETER_ID_ACTION ), NumberUtils.INTEGER_MINUS_ONE );

        Locale locale = getLocale( );
        FormResponse formResponse = FormResponseHome.findByPrimaryKey( nIdFormResponse );
        checkUserAuthorizedOnFormResponse( request, formResponse );

        if ( !canProcessAction( request, formResponse, nIdAction ) )
        {
            return redirectActionRefused( request, nIdFormResponse );
        }

        if ( _workflowService.isDisplayTasksForm( nIdAction, locale ) )
        {
            Map<String, String> model = new LinkedHashMap<>( );
            model.put( PARAMETER_ID_FORM_RESPONSE, String.valueOf( nIdFormResponse ) );
            model.put( PARAMETER_ID_ACTION, String.valueOf( nIdAction ) );

            return redirect( request, VIEW_TASKS_FORM, model );
        }

        try
        {
            if ( formResponse != null )
            {
                boolean bIsAutomaticAction = Boolean.FALSE;

                _workflowService.doProcessAction( nIdFormResponse, FormResponse.RESOURCE_TYPE, nIdAction, formResponse.getFormId( ), request, locale,
                        bIsAutomaticAction, getUser( ) );
            }
            else
            {
                // removed by another agent since the page was displayed, or a forged id
                LOGGER.debug( "The workflow action {} is not done: the form response {} does not exist", nIdAction, nIdFormResponse );
            }
        }
        catch( AppException e )
        {
            if ( e.getCause( ) instanceof ResourceWorkflowLockedException )
            {
                // Another action is in progress on this response (other agent, other instance) or its state has changed
                addError( MESSAGE_ACTION_LOCKED, locale );
            }
            else
            {
                LOGGER.error( "The workflow action {} failed on the form response {}", nIdAction, nIdFormResponse, e );
                addError( MESSAGE_ACTION_ERROR, locale );
            }
        }

        // Redirect to the correct view
        return manageRedirection( request );
    }

    /**
     * Process workflow action
     *
     * @param request
     *            The Http request
     * @return The Jsp URL of the process result
     * @throws AccessDeniedException
     */
    @Action( value = ACTION_SAVE_TASK_FORM )
    public String doSaveTaskForm( HttpServletRequest request ) throws AccessDeniedException
    {
        int nIdFormResponse = NumberUtils.toInt( request.getParameter( PARAMETER_ID_FORM_RESPONSE ), NumberUtils.INTEGER_MINUS_ONE );
        int nIdAction = NumberUtils.toInt( request.getParameter( PARAMETER_ID_ACTION ), NumberUtils.INTEGER_MINUS_ONE );

        FormResponse formResponse = FormResponseHome.findByPrimaryKey( nIdFormResponse );
        checkUserAuthorizedOnFormResponse( request, formResponse );
        int nIdForm = formResponse.getFormId( );

        if ( canProcessAction( request, formResponse, nIdAction ) )
        {
            try
            {
                String strError = _workflowService.doSaveTasksForm( nIdFormResponse, FormResponse.RESOURCE_TYPE, nIdAction, nIdForm, request, getLocale( ),
                        getUser( ) );
                if ( strError != null )
                {
                    return redirect( request, strError );
                }
            }
            catch( AppException e )
            {
                if ( e.getCause( ) instanceof ResourceWorkflowLockedException )
                {
                    addError( MESSAGE_ACTION_LOCKED, getLocale( ) );
                }
                else
                {
                    LOGGER.error( "The workflow action {} failed on the form response {}", nIdAction, nIdFormResponse, e );
                    addError( MESSAGE_ACTION_ERROR, getLocale( ) );
                }
            }
        }
        else
        {
            addError( MESSAGE_ACTION_ERROR, request.getLocale( ) );
            return redirect( request, VIEW_FORM_RESPONSE_DETAILS, PARAMETER_ID_FORM_RESPONSE, nIdFormResponse, PARAMETER_BACK_FROM_ACTION, 1 );
        }
        return manageRedirection( request );
    }

    /**
     * Cancel an action of the workflow
     * 
     * @param request
     *            The HttpServletRequest
     * @return the Jsp URL to return
     */
    @Action( value = ACTION_CANCEL_TASK_FORM, securityTokenDisabled = true )
    public String doCancelTaskForm( HttpServletRequest request )
    {
        Map<String, String> mapParameters = new LinkedHashMap<>( );
        mapParameters.put( PARAMETER_ID_FORM_RESPONSE, request.getParameter( PARAMETER_ID_FORM_RESPONSE ) );
        mapParameters.put( PARAMETER_BACK_FROM_ACTION, Boolean.TRUE.toString( ) );

        return redirect( request, VIEW_FORM_RESPONSE_DETAILS, mapParameters );
    }

    /**
     * Return the default view base url for the MultiviewFormResponseDetailsJspBean
     * 
     * @return the default view base url for the MultiviewFormResponseDetailsJspBean
     */
    protected static String getMultiviewRecordDetailsBaseUrl( )
    {
        UrlItem urlRecordDetailsBase = new UrlItem( CONTROLLER_JSP_NAME_WITH_PATH );
        urlRecordDetailsBase.addParameter( MVCUtils.PARAMETER_VIEW, VIEW_FORM_RESPONSE_DETAILS );

        return urlRecordDetailsBase.getUrl( );
    }

    /**
     * Redirect to the appropriate view
     * 
     * @param request
     *            The HttpServletRequest to retrieve data from
     * @return redirect to the appropriate view
     */
    private String manageRedirection( HttpServletRequest request )
    {
        String strWorkflowActionRedirection = request.getParameter( FormsConstants.PARAMETER_WORKFLOW_ACTION_REDIRECTION );
        if ( StringUtils.isNotBlank( strWorkflowActionRedirection ) )
        {
            MultiviewFormWorkflowRedirectionEnum workflowActionRedirectionEnum = MultiviewFormWorkflowRedirectionEnum
                    .getEnumNameByValue( strWorkflowActionRedirection );
            switch( workflowActionRedirectionEnum )
            {
                case LIST:
                    return redirectToResponseList( request );
                case DETAILS:
                    return redirectToResponseDetailView( request );
                default:
                    return defaultRedirection( request );
            }
        }
        else
        {
            return defaultRedirection( request );
        }
    }

    /**
     * Redirect to the page of the list of all responses
     * 
     * @param request
     *            The HttpServletRequest to retrieve data from
     * @return redirect to the page with the list of all records
     */
    private String redirectToResponseList( HttpServletRequest request )
    {
        return redirect( request, buildRedirecUrlWithFilterValues( ) );
    }

    /**
     * Redirect to the page of a record
     * 
     * @param request
     *            The HttpServletRequest to retrieve data from
     * @return redirect to the page of the record
     */
    private String redirectToResponseDetailView( HttpServletRequest request )
    {
        return defaultRedirection( request );
    }

    /**
     * Return to the default view which is the response detail page
     * 
     * @param request
     *            The HttpServletRequest to retrieve data from
     * @return redirect to the default view which is the page of the record
     */
    private String defaultRedirection( HttpServletRequest request )
    {

        int nIdFormResponse = NumberUtils.toInt( request.getParameter( PARAMETER_ID_FORM_RESPONSE ), NumberUtils.INTEGER_MINUS_ONE );

        if ( nIdFormResponse != NumberUtils.INTEGER_MINUS_ONE )
        {

            Map<String, String> mapParameters = new LinkedHashMap<>( );
            mapParameters.put( PARAMETER_ID_FORM_RESPONSE, String.valueOf( nIdFormResponse ) );
            mapParameters.put( PARAMETER_BACK_FROM_ACTION, Boolean.TRUE.toString( ) );

            return redirect( request, VIEW_FORM_RESPONSE_DETAILS, mapParameters );
        }
        else
        {
            LOGGER.debug( "The id of the form response is missing or not valid in the request" );

            return redirect( request, buildRedirecUrlWithFilterValues( ) );
        }
    }

    /**
     * Build the url with the values of the filter selected on the list view
     * 
     * @return the url with the values of the filter selected on the list view
     */
    private String buildRedirecUrlWithFilterValues( )
    {
        UrlItem urlRedirectWithFilterValues = new UrlItem( MultiviewFormsJspBean.getMultiviewBaseViewUrl( ) );

        if ( !MapUtils.isEmpty( _mapFilterValues ) )
        {
            for ( Entry<String, String> entryFilterNameValue : _mapFilterValues.entrySet( ) )
            {
                String strFilterName = entryFilterNameValue.getKey( );
                String strFilterValue = entryFilterNameValue.getValue( );
                try
                {
                    strFilterValue = URLEncoder.encode( strFilterValue, StandardCharsets.UTF_8.name( ) );
                }
                catch( UnsupportedEncodingException exception )
                {
                    LOGGER.debug( "Failed to encode url parameter value !" );
                }

                urlRedirectWithFilterValues.addParameter( strFilterName, strFilterValue );
            }
        }

        return urlRedirectWithFilterValues.getUrl( );
    }

}
