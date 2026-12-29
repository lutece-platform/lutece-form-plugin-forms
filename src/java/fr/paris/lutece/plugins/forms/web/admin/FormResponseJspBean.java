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

import fr.paris.lutece.portal.service.util.RepeatedErrorLog;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import jakarta.enterprise.context.SessionScoped;
import jakarta.enterprise.inject.Any;
import jakarta.enterprise.inject.Instance;
import jakarta.enterprise.inject.literal.NamedLiteral;
import jakarta.inject.Inject;
import jakarta.inject.Named;
import jakarta.servlet.http.HttpServletRequest;

import org.apache.commons.collections.CollectionUtils;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.math.NumberUtils;

import fr.paris.lutece.api.user.User;
import fr.paris.lutece.plugins.forms.business.Form;
import fr.paris.lutece.plugins.forms.business.FormHome;
import fr.paris.lutece.plugins.forms.business.FormMessage;
import fr.paris.lutece.plugins.forms.business.FormMessageHome;
import fr.paris.lutece.plugins.forms.business.FormResponse;
import fr.paris.lutece.plugins.forms.business.FormResponseHome;
import fr.paris.lutece.plugins.forms.business.Step;
import fr.paris.lutece.plugins.forms.business.StepHome;
import fr.paris.lutece.plugins.forms.exception.FormNotFoundException;
import fr.paris.lutece.plugins.forms.exception.FormResponseAlreadySubmittedException;
import fr.paris.lutece.plugins.forms.exception.MaxFormResponseException;
import fr.paris.lutece.plugins.forms.exception.QuotaLockTimeoutException;
import fr.paris.lutece.plugins.forms.exception.QuestionValidationException;
import fr.paris.lutece.plugins.forms.service.FormService;
import fr.paris.lutece.plugins.forms.service.FormsResourceIdService;
import fr.paris.lutece.plugins.forms.service.upload.FormsAsynchronousUploadHandler;
import fr.paris.lutece.plugins.forms.util.FormsConstants;
import fr.paris.lutece.plugins.forms.util.FormsUtils;
import fr.paris.lutece.plugins.forms.util.FormsResponseUtils;
import fr.paris.lutece.plugins.forms.web.FormResponseManager;
import fr.paris.lutece.plugins.forms.web.StepDisplayTree;
import fr.paris.lutece.plugins.forms.web.breadcrumb.IBreadcrumb;
import fr.paris.lutece.plugins.forms.web.entrytype.DisplayType;
import fr.paris.lutece.portal.service.admin.AccessDeniedException;
import fr.paris.lutece.portal.service.i18n.I18nService;
import fr.paris.lutece.portal.service.util.AppException;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import fr.paris.lutece.portal.service.workgroup.AdminWorkgroupService;
import fr.paris.lutece.portal.web.constants.Messages;
import fr.paris.lutece.portal.util.mvc.admin.annotations.Controller;
import fr.paris.lutece.portal.web.cdi.mvc.Models;
import fr.paris.lutece.portal.util.mvc.commons.annotations.Action;
import fr.paris.lutece.portal.util.mvc.commons.annotations.View;
import fr.paris.lutece.portal.service.template.HtmlMarkup;
import fr.paris.lutece.util.url.UrlItem;

@SessionScoped
@Named
@Controller( controllerJsp = "ManageFormResponse.jsp", controllerPath = "jsp/admin/plugins/forms/", right = "FORMS_MANAGEMENT", securityTokenEnabled=true )
public class FormResponseJspBean extends AbstractJspBean
{
    private static final Logger LOGGER = LogManager.getLogger( );
	private static final long serialVersionUID = 1L;
	
	// Views
	private static final String VIEW_STEP = "stepView";
	private static final String VIEW_ERROR = "errorView";
	
	// Actions
	private static final String ACTION_SAVE_FORM_RESPONSE = "doSaveResponse";
	private static final String ACTION_SAVE_STEP = "doSaveStep";
	private static final String ACTION_RESET_BACKUP = "doResetBackup";
	private static final String ACTION_SAVE_FOR_BACKUP = "doSaveForBackup";
	private static final String ACTION_PREVIOUS_STEP = "doReturnStep";
	private static final String ACTION_GO_TO_STEP = "doGoToStep";
	private static final String ACTION_FORM_RESPONSE_SUMMARY = "formResponseSummary";
	private static final String ACTION_SAVE_FORM_RESPONSE_SUMMARY = "doSaveResponseSummary";
    private static final String ACTION_ADD_ITERATION = "addIteration";
    private static final String ACTION_REMOVE_ITERATION = "removeIteration";

    // Security token shared by the step form and the summary: the same form posts several actions (save the step, summary, add an iteration...).
    // The navigation actions (previous step, go to step) are not checked, but they render the step form: they must generate its token too.
    private static final String SECURITY_TOKEN_FORM_RESPONSE = "formResponse";
	
	// Templates
	private static final String TEMPLATE_VIEW_STEP = "/admin/plugins/forms/step_view.html";
	private static final String TEMPLATE_FORM_SUBMITTED = "/admin/plugins/forms/form_submitted_view.html";
	private static final String TEMPLATE_VIEW_FORM_RESPONSE_SUMMARY = "/admin/plugins/forms/form_response_summary.html";
	private static final String TEMPLATE_VIEW_ERROR_PAGE = "/admin/plugins/forms/error_view.html";

	// Properties for page titles
    private static final String PROPERTY_PAGE_TITLE_CREATE_FORM_RESPONSE = "forms.create_form_response.pageTitle";
    private static final String PROPERTY_PAGE_TITLE_ERROR_FORM_RESPONSE = "forms.error_form_response.pageTitle";
    
    // Markers
    private static final String STEP_HTML_MARKER = "stepContent";
    private static final String MARK_FORM_TITLE = "formTitle";
    private static final String MARK_LIST_SUMMARY_STEP_DISPLAY = "list_summary_step_display";

    // Message
    private static final String MESSAGE_ERROR_REMOVE_ITERATION = "forms.error.remove.iteration";
    
    // Other
    @Inject
    private FormService _formService;
    @Inject
    private FormsAsynchronousUploadHandler _formsAsynchronousUploadHandler;
    private transient Controller _controller = getClass( ).getAnnotation( Controller.class );
    private FormResponseManager _formResponseManager;
    private Step _currentStep;
    private StepDisplayTree _stepDisplayTree;
    private IBreadcrumb _breadcrumb;
    @Inject
    @Any
    private Instance<IBreadcrumb> _breadcrumbInstance;
	
    /**
     * Get the step view
     * 
     * @param request
     *            The HttpServlet Request 
     * @return the view step content
     * 
     */
    @View( value = VIEW_STEP, securityTokenAction = SECURITY_TOKEN_FORM_RESPONSE )
    public String getStepView( HttpServletRequest request ) throws AccessDeniedException
    {

    	if ( FormsConstants.PARAMETER_INIT.equals( request.getParameter( FormsConstants.PARAMETER_INIT ) ) )
        {
            init( request );
        }

        int nIdForm = NumberUtils.toInt( request.getParameter( FormsConstants.PARAMETER_ID_FORM ), FormsConstants.DEFAULT_ID_VALUE );

        if ( nIdForm != FormsConstants.DEFAULT_ID_VALUE && ( _currentStep == null || nIdForm != _currentStep.getIdForm( ) ) )
        {
            init( nIdForm );
        }

        if ( _currentStep == null )
        {
        	addError( FormsConstants.MESSAGE_ERROR_NO_STEP, getLocale( ) );
           	return redirectView(request, VIEW_ERROR );
        }

        Form form = FormHome.findByPrimaryKey( _currentStep.getIdForm( ) );
        checkUserAuthorizedOnForm( form, request );
       if ( !(FormsResponseUtils.checkNumberMaxResponseForm( form ) ) )
       {
           	addError( FormsConstants.MESSAGE_ERROR_NUMBER_MAX_RESPONSE_FORM, getLocale( ) );
           	return redirectView(request, VIEW_ERROR );
        }        
        Models model = getRequestModel( );
        
        if ( form.isActive( ) )
        {
            if ( _breadcrumb == null )
            {
                _breadcrumb = _breadcrumbInstance.select( NamedLiteral.of( form.getBreadcrumbName( ) ) ).get( );
            }
            initFormResponseManager( form, getUser().getAccessCode( ) );

            // Check if the current Form response is loaded from saved progress
            if ( _formResponseManager.getFormResponse( ).isFromSave( ) )
            {
                // Actions that require the page to be reloaded with new step, components, fields, etc.
                String strActionNextStep = request.getParameter( FormsConstants.PARAMETER_ACTION_PREFIX + ACTION_SAVE_STEP );
                String strActionAddIteration = request.getParameter( FormsConstants.PARAMETER_ACTION_PREFIX + ACTION_ADD_ITERATION );
                String strActionRemoveIteration = request.getParameter( FormsConstants.PARAMETER_ACTION_PREFIX + ACTION_REMOVE_ITERATION );

                // Check if the page is being loaded after the user saved their progress
                if ( strActionNextStep == null && strActionAddIteration == null && strActionRemoveIteration == null
                        && _formResponseManager.getCurrentStep( ) != null )
                {
                    // Make sure to retrieve the current step's data, components, fields, etc., when loading the page
                    _currentStep = _formResponseManager.getCurrentStep( );
                    _stepDisplayTree = new StepDisplayTree( _currentStep.getId( ), _formResponseManager.getFormResponse( ) );
                }

                Object [ ] args = {
                        _formResponseManager.getFormResponseUpdateDate(),
                };

                model.put( FormsConstants.MARK_INFO, I18nService.getLocalizedString( FormsConstants.MESSAGE_LOAD_BACKUP, args, getLocale( ) ) );
            }

            if ( _stepDisplayTree == null || _currentStep.getId( ) != _stepDisplayTree.getStep( ).getId( ) )
            {
                _stepDisplayTree = new StepDisplayTree( _currentStep.getId( ), _formResponseManager.getFormResponse( ) );
                _formResponseManager.add( _currentStep );
            }
            
            Map<String, Object> modelForStep = _breadcrumb.getModelForCurrentStep( request, _formResponseManager );
            // Set whether the current form's responses are from a backed up save or not
            modelForStep.put( FormsConstants.MARK_HAS_BACKUP_RESPONSE, _formResponseManager.getFormResponse( ).isFromSave( ) );
            _stepDisplayTree.addModel( modelForStep );

            getFormStepModel( form, request, model  );       
            String strTitleForm = I18nService.getLocalizedString( FormsConstants.MESSAGE_STEP_TITLE, new String [ ] {
                    form.getTitle( ), _currentStep.getTitle( )
            }, getLocale( ) );
            
            model.put( MARK_FORM_TITLE, strTitleForm );
        }
        else
        {	
        	 if ( StringUtils.isNotEmpty( form.getUnavailableMessage( ) ) )
             {
        		 addError( form.getUnavailableMessage( ) );
             }
             else
             {
             	addError( FormsConstants.MESSAGE_ERROR_INACTIVE_FORM, getLocale( ) );
             }
        	
        	return redirectView(request, VIEW_ERROR );
        }
        
        return getPage( PROPERTY_PAGE_TITLE_CREATE_FORM_RESPONSE, TEMPLATE_VIEW_STEP );
    }
    
    /**
     * 
     * @param request
     *            The Http request
     * @return the String
     * 
     */
    @View( value = VIEW_ERROR )
    public String getErrorView( HttpServletRequest request )
    {
    	Models model = getRequestModel( );
        
        return getPage( PROPERTY_PAGE_TITLE_ERROR_FORM_RESPONSE, TEMPLATE_VIEW_ERROR_PAGE );
    }
    
    /**
     * 
     * @param request
     *            The Http request
     * @return the view
     */
    @Action( value = ACTION_SAVE_STEP, securityTokenAction = SECURITY_TOKEN_FORM_RESPONSE )
    public String doSaveStep( HttpServletRequest request ) throws AccessDeniedException
    {
    	try
        {	
    		findFormFrom( request );
            FormsResponseUtils.fillResponseManagerWithResponses( request, true, _formResponseManager, _stepDisplayTree.getQuestions( ), true );
        }
        catch( FormNotFoundException | QuestionValidationException e )
        {
        	LOGGER.debug( "The answers of the step are refused: {}", e.getClass( ).getSimpleName( ) );
        	return getStepView(  request );
        }

        List<String> errorList = new ArrayList<>( );

        Step currentStep = FormsResponseUtils.getNextStep( _currentStep.getId( ), errorList, _formResponseManager, getLocale( ) );
        _currentStep = currentStep != null ? currentStep : _currentStep;

        return getStepView( request );
    }
    
    /**
     * 
     * @param request
     *            The Http request
     * @return the view
     */
    @Action( value = ACTION_SAVE_FORM_RESPONSE, securityTokenAction = SECURITY_TOKEN_FORM_RESPONSE )
    public String doSaveFormResponse( HttpServletRequest request ) throws AccessDeniedException
    {
        Form form = null;
        try
        {
        	form = findFormFrom( request );
            FormsResponseUtils.fillResponseManagerWithResponses( request, true, _formResponseManager, _stepDisplayTree.getQuestions( ), true );
        }
        catch( FormNotFoundException | QuestionValidationException exception )
        {
        	return getStepView(  request );
        }

        return doSaveResponse( request, form );
    }
    
    /**
     * 
     * @param request
     *            The Http request
     * @return the View
     */
    @Action( value = ACTION_PREVIOUS_STEP, securityTokenDisabled = true, securityTokenAction = SECURITY_TOKEN_FORM_RESPONSE )
    public String doReturnStep( HttpServletRequest request ) throws AccessDeniedException
    {
        try
        {
        	findFormFrom( request );
            FormsResponseUtils.fillResponseManagerWithResponses( request, false, _formResponseManager, _stepDisplayTree.getQuestions( ), true );
        }
        catch( FormNotFoundException | QuestionValidationException exception )
        {
            return getStepView(  request );
        }
        _formResponseManager.popStep( );

        _currentStep = _formResponseManager.getCurrentStep( );

        _stepDisplayTree = new StepDisplayTree( _currentStep.getId( ), _formResponseManager.getFormResponse( ) );

        return  getStepView( request );
    }
    
    /**
     * 
     * @param request
     *            The Http request
     * @return the View
     */
    @Action( value = ACTION_GO_TO_STEP, securityTokenDisabled = true, securityTokenAction = SECURITY_TOKEN_FORM_RESPONSE )
    public String doGoToStep( HttpServletRequest request ) throws AccessDeniedException
    {
        try
        {
        	findFormFrom( request );
        	FormsResponseUtils.fillResponseManagerWithResponses( request, false, _formResponseManager, _stepDisplayTree.getQuestions( ), true );
        }
        catch( FormNotFoundException | QuestionValidationException e )
        {
            return getStepView( request );
        }

        int nIndexStep = NumberUtils.toInt( request.getParameter( FormsConstants.PARAMETER_ACTION_GO_TO_STEP ), FormsConstants.INCORRECT_ID );

        _currentStep = _formResponseManager.goTo( nIndexStep );

        _stepDisplayTree = new StepDisplayTree( _currentStep.getId( ), _formResponseManager.getFormResponse( ) );

        return getStepView(  request );
    }
    
    /**
     * 
     * @param request
     *            The Http request
     * @return the View
     */
    @Action( value = ACTION_SAVE_FOR_BACKUP, securityTokenAction = SECURITY_TOKEN_FORM_RESPONSE )
    public String doSaveForBackup( HttpServletRequest request ) throws AccessDeniedException
    {
        try
        {
        	findFormFrom( request );
            FormsResponseUtils.fillResponseManagerWithResponses( request, true, _formResponseManager, _stepDisplayTree.getQuestions( ), true );
        }
        catch( FormNotFoundException | QuestionValidationException exception )
        {
        	return getStepView(  request );
        }

        FormResponse formResponse = _formResponseManager.getFormResponse( );
        formResponse.setAdmin( getUser().getAccessCode( ) );

        try
        {
            _formService.saveFormForBackup( formResponse );
        }
        catch( FormResponseAlreadySubmittedException e )
        {
            // The draft has been submitted or reset from another window
            addError( FormsConstants.MESSAGE_ERROR_ALREADY_SUBMITTED, getLocale( ) );
        }
        catch( AppException e )
        {
            // The backup has been rolled back : tell the user rather than let them believe it was saved
            LOGGER.error( "The backup of the response {} of the form {} is not saved, nothing has been changed", formResponse.getId( ), formResponse.getFormId( ), e );
            addError( FormsConstants.MESSAGE_ERROR_SAVING_FORM_RESPONSE, getLocale( ) );
        }

        return getStepView(  request );
    }
    
    /**
     * Removes Backup
     * 
     * @param request
     *            The Http request
     * @return the View
     */
    @Action( value = ACTION_RESET_BACKUP, securityTokenAction = SECURITY_TOKEN_FORM_RESPONSE )
    public String doResetBackup( HttpServletRequest request ) throws AccessDeniedException
    {
        Form form = null;       
        try
        {
			form = findFormFrom( request );
		}
        catch (FormNotFoundException e)
        {
        	return getStepView(  request );
		}

        _formService.removeFormBackup( _formResponseManager.getFormResponse( ) );
        init( form.getId( ) );
         
        return getStepView(  request );
    }
    
    /**
     * Gives the summary page
     * 
     * @param request
     *            The request
     * @return the summary page
     */
    @Action( value = ACTION_FORM_RESPONSE_SUMMARY, securityTokenAction = SECURITY_TOKEN_FORM_RESPONSE )
    public String doFormResponseSummary( HttpServletRequest request ) throws AccessDeniedException
    {
        Form form = null;
        
        try 
        {
			form = findFormFrom( request );
			FormsResponseUtils.fillResponseManagerWithResponses( request, true, _formResponseManager, _stepDisplayTree.getQuestions( ), true );
		} 
        catch ( FormNotFoundException | QuestionValidationException e ) 
        {
			return getStepView( request );
		}

        if ( form.isCountResponses( ) )
        {
            form.setCurrentNumberResponse( FormHome.getNumberOfResponseForms( form.getId( ) ) );
        }

        Models model = buildModelForSummary( request );
        model.put( FormsConstants.MARK_ID_FORM, form.getId( ) );
        model.put( FormsConstants.MARK_FORM, form );
        
        return getPage( form.getTitle( ), TEMPLATE_VIEW_FORM_RESPONSE_SUMMARY );
    }
    
    /**
     * 
     * @param request
     *            The Http request
     * @return the view
     */
    @Action( value = ACTION_SAVE_FORM_RESPONSE_SUMMARY, securityTokenAction = SECURITY_TOKEN_FORM_RESPONSE )
    public synchronized String doSaveFormResponseSummary( HttpServletRequest request ) throws AccessDeniedException
    {
        Form form = null;
        
        try 
        {
			form = findFormFrom( request );
		} 
        catch (FormNotFoundException e1)
        {
			return getStepView( request );
		}
        
    	return doSaveResponse(request, form);
    }

    /**
     * Adds an iteration
     *
     * @param request
     *            the request
     * @return the XPage
     */
    @Action( value = ACTION_ADD_ITERATION, securityTokenAction = SECURITY_TOKEN_FORM_RESPONSE )
    public synchronized String doAddIteration( HttpServletRequest request ) throws AccessDeniedException
    {
        try
        {
            FormsResponseUtils.fillResponseManagerWithResponses( request, false, _formResponseManager, _stepDisplayTree.getQuestions( ), false );
        }
        catch( QuestionValidationException exception )
        {
            return getStepView(  request );
        }

        int nIdGroup = NumberUtils.toInt( request.getParameter( FormsConstants.PARAMETER_ACTION_PREFIX + ACTION_ADD_ITERATION ),
                FormsConstants.DEFAULT_ID_VALUE );

        if ( nIdGroup != FormsConstants.DEFAULT_ID_VALUE )
        {
            _stepDisplayTree.iterate( nIdGroup );
        }

        return getStepView(  request );
    }

    /**
     * Remove an iteration
     *
     * @param request
     *            the request
     * @return the XPage
     */
    @Action( value = ACTION_REMOVE_ITERATION, securityTokenAction = SECURITY_TOKEN_FORM_RESPONSE )
    public synchronized String doRemoveIteration( HttpServletRequest request ) throws AccessDeniedException
    {
        try
        {
            FormsResponseUtils.fillResponseManagerWithResponses( request, false, _formResponseManager, _stepDisplayTree.getQuestions( ), false );
        }
        catch( QuestionValidationException exception )
        {
            return getStepView(  request );
        }


        String strIterationInfo = request.getParameter( FormsConstants.PARAMETER_ACTION_PREFIX + ACTION_REMOVE_ITERATION );

        int nIdGroupParent;
        int nIndexIteration;

        // <id of the group>_<index of the iteration>: the group checks the index
        String [ ] arrayIterationInfo = StringUtils.split( strIterationInfo, FormsConstants.SEPARATOR_UNDERSCORE );

        if ( arrayIterationInfo != null && arrayIterationInfo.length == 2 ){
            nIdGroupParent = NumberUtils.toInt( arrayIterationInfo [0], FormsConstants.INCORRECT_ID );
            nIndexIteration = NumberUtils.toInt( arrayIterationInfo [1], FormsConstants.INCORRECT_ID );
        } else {
            addError( MESSAGE_ERROR_REMOVE_ITERATION, getLocale() );
            return redirectView( request, VIEW_ERROR );
        }

        _stepDisplayTree.removeIteration( request, nIdGroupParent, nIndexIteration );

        return getStepView(  request );
    }




    /**
     * initialize the object.
     */
    private void init( HttpServletRequest request)
    {
        _formResponseManager = null;
        _currentStep = null;
        _stepDisplayTree = null;
        _breadcrumb = null;
        _formsAsynchronousUploadHandler.removeSessionFiles( request.getSession( ) );
    }
    
    /**
     * initialize the object
     * 
     * @param nIdForm
     *            id form
     */
    private void init( int nIdForm )
    {
        _currentStep = StepHome.getInitialStep( nIdForm );
        _formResponseManager = null;
        _stepDisplayTree = null;
        _breadcrumb = null;
    }
    
    /**
     * Build and init a {@code FormResponseManager} object from a back up
     * 
     * @param form
     *            The form
     * @param strAdminId
     *            The admin id
     * @return the created {@code FormResponseManager} object
     */
    private void initFormResponseManager( Form form, String strAdminId )
    {
        if( _formResponseManager == null ) 
        {
	        List<FormResponse> listFormResponse = FormResponseHome.getFormResponseByAdminAndForm( strAdminId, form.getId( ), true );
	
	        if ( CollectionUtils.isNotEmpty( listFormResponse ) )
	        {
	            _formResponseManager = new FormResponseManager( listFormResponse.get( 0 ) );
	        }
	        else
	        {
	            _formResponseManager = new FormResponseManager( form );
	        }
	
        }
    }
    private String doSaveResponse( HttpServletRequest request, Form form ) throws AccessDeniedException
    {
        _currentStep = _formResponseManager.getCurrentStep( );
        if ( !_formResponseManager.validateFormResponses( ) )
        {
            _stepDisplayTree = new StepDisplayTree( _currentStep.getId( ), _formResponseManager.getFormResponse( ) );
            return getStepView(  request );
        }
        if ( !_currentStep.isFinal( ) )
        {
            _stepDisplayTree = new StepDisplayTree( _currentStep.getId( ), _formResponseManager.getFormResponse( ) );
            addError( FormsConstants.MESSAGE_ERROR_STEP_NOT_FINAL, getLocale( ) );
            return getStepView(  request );
        }
        
        _formResponseManager.getFormResponse( ).setAdmin( getUser( ).getAccessCode( ) );
        
        try
        {
			_formService.saveFormResponse( _formResponseManager.getFormResponse( ) );
		} 
        catch ( QuotaLockTimeoutException e )
        {
            // Too many simultaneous submissions: the quota is not necessarily reached, the user can try again
            addError( FormsConstants.MESSAGE_ERROR_QUOTA_BUSY, getLocale( ) );
            return redirectView( request, VIEW_ERROR );
        }
        catch ( FormResponseAlreadySubmittedException e )
        {
            // The draft has been submitted or reset from another window
            addError( FormsConstants.MESSAGE_ERROR_ALREADY_SUBMITTED, getLocale( ) );
            return redirectView( request, VIEW_ERROR );
        }
        catch ( MaxFormResponseException e )
        {
			addError( FormsConstants.MESSAGE_ERROR_NUMBER_MAX_RESPONSE_FORM, getLocale( ) );
			// The response is not saved: no form action on it
			return redirectView( request, VIEW_ERROR );
		}
        catch ( AppException e )
        {
            // The response has been rolled back : tell the user rather than let them believe it was saved
            LOGGER.error( "Unable to save the response of the form {}. The response has been rolled back.", form.getId( ), e );
            addError( FormsConstants.MESSAGE_ERROR_SAVING_FORM_RESPONSE, getLocale( ) );
            return redirectView( request, VIEW_ERROR );
        }
        
        try
        {
            _formService.processFormAction( form, _formResponseManager.getFormResponse( ) );
        }
        catch( RuntimeException e )
        {
            // the response is saved: the user gets the confirmation
            LOGGER.error( "The response {} of the form {} is saved but its workflow did not start completely: check its state, its automatic actions and its acknowledgement",
                    _formResponseManager.getFormResponse( ).getId( ), form.getId( ), RepeatedErrorLog.withoutMessages( e ) );
        }

        Models model = getRequestModel( );

        model.put( FormsConstants.PARAMETER_ID_FORM, form.getId( ) );

        FormMessage formMessage = FormMessageHome.findByForm( form.getId( ) );
        boolean bIsEndMessageDisplayed = formMessage.getEndMessageDisplay( );
        String strBackUrl = getBackUrl( form, bIsEndMessageDisplayed );
        init( request );

        if ( formMessage.getEndMessageDisplay( ) )
        {
            model.put( FormsConstants.MARK_INFO, formMessage.getEndMessage( ) );
            if( StringUtils.isNotBlank(formMessage.getLabelEndMessageButton( ) ) )
            {
                model.put( FormsConstants.MARK_LABEL_BUTTON, formMessage.getLabelEndMessageButton( ) );
            }

        }
        else
        {
        	 return redirect( request, strBackUrl );
        }

        model.put( FormsConstants.PARAMETER_BACK_URL, strBackUrl );

        return getPage( form.getTitle( ), TEMPLATE_FORM_SUBMITTED );
    }
    
    /**
     * @param form
     *            The form to display
     * @param request
     *            The Http request
     * @param model
     *            The model for view
     */
    private void getFormStepModel( Form form, HttpServletRequest request, Models model )
    {
        FormsResponseUtils.populateFormWithLogoAndNumberResponse(form);
        model.put( FormsConstants.MARK_FORM, form );
        model.put( FormsConstants.MARK_FORM_TOP_BREADCRUMB, HtmlMarkup.of( _breadcrumb.getTopHtml( request, _formResponseManager ) ) );
        model.put( FormsConstants.MARK_FORM_BOTTOM_BREADCRUMB, HtmlMarkup.of( _breadcrumb.getBottomHtml( request, _formResponseManager ) ) );
        model.put( STEP_HTML_MARKER, HtmlMarkup.of( _stepDisplayTree.getCompositeHtml( request, _formResponseManager.findAllResponses( ), getLocale( ), DisplayType.SUBMIT_BACKOFFICE ) ) );
    }
    /**
     * Builds the model for the summary page
     * 
     * @param request
     *            the request
     * @return the model
     */
    private Models buildModelForSummary( HttpServletRequest request )
    {
        Models mapFormResponseSummaryModel = getRequestModel( );

        List<Step> listValidatedStep = _formResponseManager.getValidatedSteps( );

        List<String> listStepHtml = FormsResponseUtils.buildStepsHtml( request, listValidatedStep, _formResponseManager, false );
        mapFormResponseSummaryModel.put( MARK_LIST_SUMMARY_STEP_DISPLAY, HtmlMarkup.ofAll( listStepHtml ) );
        return mapFormResponseSummaryModel;
    }
    
    /**
     * Checks that the user may enter a response to the form in the back office: the RBAC permission VIEW_FORM_RESPONSE on the form (the one that
     * shows the link in the list of the forms) and the workgroup of the form
     * 
     * @param form
     *            the form
     * @param request
     *            the request
     * @throws AccessDeniedException
     *             if the user is not authorized on the form
     */
    private void checkUserAuthorizedOnForm( Form form, HttpServletRequest request ) throws AccessDeniedException
    {
        if ( form == null )
        {
            throw new AccessDeniedException( UNAUTHORIZED );
        }
        checkUserPermission( Form.RESOURCE_TYPE, String.valueOf( form.getId( ) ), FormsResourceIdService.PERMISSION_VIEW_FORM_RESPONSE, request, null );
        checkWorkgroupPermission( form, request );
    }

    /**
     * Finds the form from the specified request
     * 
     * @param request
     *            the request
     * @return the found form, or {@code null} if not found
     * @throws FormNotFoundException
     *             if the form is not found
     */
    private Form findFormFrom( HttpServletRequest request ) throws FormNotFoundException, AccessDeniedException
    {
        Form form = null;

        if ( _currentStep == null )
        {
            int nIdForm = NumberUtils.toInt( request.getParameter( FormsConstants.PARAMETER_ID_FORM ), FormsConstants.INCORRECT_ID );

            if ( nIdForm != FormsConstants.INCORRECT_ID )
            {
                form = FormHome.findByPrimaryKey( nIdForm );

                // A form outside the workgroups of the user is not found
                if ( form == null || !AdminWorkgroupService.isAuthorized( form, (User) getUser( ) ) )
                {
                    throw new FormNotFoundException( );
                }

                init( nIdForm );
            }
            else
            {
                throw new FormNotFoundException( );
            }
        }
        else
        {
            form = FormHome.findByPrimaryKey( _currentStep.getIdForm( ) );
        }

        checkUserAuthorizedOnForm( form, request );

        return form;
    }
    
    /**
     * get the Back Url
     * @param form
     *            The Form
     * @param bIsEndMessageDisplayed
     *            {@code true} if the end message is displayed, {@code false} otherwise
     * @return the back URL
     */
    private String getBackUrl( Form form, boolean bIsEndMessageDisplayed )
    {
        if ( FormsUtils.isSafeReturnUrl( form.getReturnUrl( ) ) )
        {
            return form.getReturnUrl( );
        }
        else
        {
            UrlItem url = null;
            
            if ( bIsEndMessageDisplayed )
            {
                url = new UrlItem( getController( ).controllerPath( ) + getViewUrl( VIEW_STEP ) );
            }
            else
            {
                url = new UrlItem( getViewUrl( VIEW_STEP ) );
            }
            
            url.addParameter( FormsConstants.PARAMETER_ID_FORM, form.getId( ) );

            return url.getUrl( );
        }
    }

    /**
     * Get the {@link Controller} annotation associated with this class
     *
     * @return the {@code Controller} annotation of the class
     */
    private Controller getController( )
    {
        if ( _controller == null )
        {
            _controller = getClass().getAnnotation( Controller.class );
        }
        return _controller;
    }
}
