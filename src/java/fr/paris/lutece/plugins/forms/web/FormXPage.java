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
package fr.paris.lutece.plugins.forms.web;

import fr.paris.lutece.portal.service.util.RepeatedErrorLog;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

import jakarta.enterprise.context.SessionScoped;
import jakarta.enterprise.inject.Any;
import jakarta.enterprise.inject.Instance;
import jakarta.enterprise.inject.literal.NamedLiteral;
import jakarta.inject.Inject;
import jakarta.inject.Named;
import jakarta.servlet.http.HttpServletRequest;

import fr.paris.lutece.plugins.forms.business.*;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import fr.paris.lutece.portal.service.util.AppException;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.math.NumberUtils;

import fr.paris.lutece.plugins.forms.exception.FormNotFoundException;
import fr.paris.lutece.plugins.forms.exception.FormResponseAlreadySubmittedException;
import fr.paris.lutece.plugins.forms.exception.MaxFormResponseException;
import fr.paris.lutece.plugins.forms.exception.QuotaLockTimeoutException;
import fr.paris.lutece.plugins.forms.exception.QuestionValidationException;
import fr.paris.lutece.plugins.forms.service.FormService;
import fr.paris.lutece.plugins.forms.service.entrytype.EntryTypeAutomaticFileReading;
import fr.paris.lutece.plugins.forms.service.upload.FormsAsynchronousUploadHandler;
import fr.paris.lutece.plugins.forms.util.FormsConstants;
import fr.paris.lutece.plugins.forms.util.FormsResponseUtils;
import fr.paris.lutece.plugins.forms.util.FormsUtils;
import fr.paris.lutece.plugins.forms.web.breadcrumb.IBreadcrumb;
import fr.paris.lutece.plugins.forms.web.entrytype.DisplayType;
import fr.paris.lutece.plugins.forms.web.http.SynchronousHttpServletRequestWrapper;
import fr.paris.lutece.plugins.genericattributes.business.GenericAttributeError;
import fr.paris.lutece.plugins.genericattributes.business.Response;
import fr.paris.lutece.plugins.genericattributes.service.entrytype.IEntryTypeService;
import fr.paris.lutece.portal.business.file.FileHome;
import fr.paris.lutece.portal.business.physicalfile.PhysicalFileHome;
import fr.paris.lutece.portal.service.accesscontrol.AccessControlService;
import fr.paris.lutece.portal.service.admin.AccessDeniedException;
import fr.paris.lutece.portal.service.captcha.ICaptchaService;
import fr.paris.lutece.portal.service.i18n.I18nService;
import fr.paris.lutece.portal.service.message.SiteMessage;
import fr.paris.lutece.portal.service.message.SiteMessageException;
import fr.paris.lutece.portal.service.message.SiteMessageService;
import fr.paris.lutece.portal.service.security.LuteceUser;
import fr.paris.lutece.portal.service.security.SecurityService;
import fr.paris.lutece.portal.service.security.SecurityTokenService;
import fr.paris.lutece.portal.service.security.UserNotSignedException;
import fr.paris.lutece.portal.service.upload.MultipartItem;
import fr.paris.lutece.portal.business.accesscontrol.AccessControlSessionData;
import fr.paris.lutece.portal.service.util.AppPathService;
import fr.paris.lutece.portal.service.util.AppPropertiesService;
import fr.paris.lutece.portal.service.util.BeanUtils;
import fr.paris.lutece.portal.util.mvc.commons.annotations.Action;
import fr.paris.lutece.portal.util.mvc.commons.annotations.View;
import fr.paris.lutece.portal.util.mvc.utils.MVCUtils;
import fr.paris.lutece.portal.util.mvc.xpage.MVCApplication;
import fr.paris.lutece.portal.web.cdi.mvc.Models;
import fr.paris.lutece.portal.util.mvc.xpage.annotations.Controller;
import fr.paris.lutece.portal.web.upload.MultipartHttpServletRequest;
import fr.paris.lutece.portal.web.xpages.XPage;
import fr.paris.lutece.portal.service.template.HtmlMarkup;
import fr.paris.lutece.util.url.UrlItem;

/**
 *
 * Controller for form display
 *
 */
@SessionScoped
@Named( "forms.xpage.forms" )
@Controller( xpageName = FormXPage.XPAGE_NAME, pageTitleI18nKey = FormXPage.MESSAGE_PAGE_TITLE, pagePathI18nKey = FormXPage.MESSAGE_PATH, securityTokenEnabled=false )
public class FormXPage extends MVCApplication
{
    private static final Logger LOGGER = LogManager.getLogger( );
    protected static final String XPAGE_NAME = "forms";
    private static final long serialVersionUID = -8380962697376893817L;

    // Messages
    protected static final String MESSAGE_PAGE_TITLE = "forms.xpage.form.view.pageTitle";
    protected static final String MESSAGE_PATH = "forms.xpage.form.view.pagePathLabel";
    protected static final String MESSAGE_ERROR_NOT_RESPONSE_AGAIN_FORM = "forms.xpage.form.error.limitNumberResponse";
    protected static final String MESSAGE_ERROR_CONTROL = "forms.xpage.form.error.control";
    protected static final String MESSAGE_LIST_FORMS_PAGETITLE = "forms.xpage.listForms.pagetitle";
    protected static final String MESSAGE_LIST_FORMS_PATHLABEL = "forms.xpage.listForms.pathlabel";
    private static final String MESSAGE_WARNING_LOST_SESSION = "forms.warning.lost.session";
    private static final String MESSAGE_ERROR_ACCESS_CONTROL_NOT_PASSED = "forms.error.form.accessControlNotPassed";
    private static final String MESSAGE_WARNING_CAPTCHA = "forms.warning.wrong.captcha";
    private static final String MESSAGE_WARNING_INACTIVE_STATE_BYPASSED = "forms.warning.inactive.state.bypassed";
    private static final String MESSAGE_ERROR_TOKEN = "Invalid security token";
    private static final String MESSAGE_WARNING_INVALID_FORM_SESSION = "forms.warning.invalid.form.session";
    private static final String MESSAGE_WARNING_INVALID_TOKEN = "forms.warning.invalid.token";
    private static final String MESSAGE_ERROR_BACKUP_NEEDS_AUTHENTICATION = "forms.error.form.backupNeedsAuthentication";
    private static final String MESSAGE_FORM_SUBMITTED = "forms.message.form.submitted";

    // Views
    private static final String VIEW_LIST_FORM = "listForm";
    protected static final String VIEW_STEP = "stepView";

    // Actions
    private static final String ACTION_SAVE_FORM_RESPONSE = "doSaveResponse";
    private static final String ACTION_SAVE_STEP = "doSaveStep";
    private static final String ACTION_RESET_BACKUP = "doResetBackup";
    private static final String ACTION_SAVE_FOR_BACKUP = "doSaveForBackup";
    private static final String ACTION_PREVIOUS_STEP = "doReturnStep";
    private static final String ACTION_GO_TO_STEP = "doGoToStep";
    private static final String ACTION_FORM_RESPONSE_SUMMARY = "formResponseSummary";
    private static final String ACTION_SAVE_FORM_RESPONSE_SUMMARY = "doSaveResponseSummary";

    // Actions
    private static final String ACTION_UPLOAD = "doSynchronousUploadDocument";
    private static final String ACTION_ADD_ITERATION = "addIteration";
    private static final String ACTION_REMOVE_ITERATION = "removeIteration";

    // Templates
    private static final String TEMPLATE_VIEW_STEP = "/skin/plugins/forms/step_view.html";
    private static final String TEMPLATE_FORM_SUBMITTED = "/skin/plugins/forms/form_submitted_view.html";
    private static final String TEMPLATE_VIEW_FORM_RESPONSE_SUMMARY = "/skin/plugins/forms/form_response_summary.html";
    private static final String TEMPLATE_LIST_FORMS = "skin/plugins/forms/list_forms.html";

    // Markers
    private static final String STEP_HTML_MARKER = "stepContent";
    private static final String MARK_LIST_SUMMARY_STEP_DISPLAY = "list_summary_step_display";
    private static final String MARK_FORM_LIST = "form_list";
    private static final String MARK_DISPLAY_CAPTCHA = "display_captcha";
    private static final String MARK_CAPTCHA = "captcha";
    private static final String LAST_INIT_STATE = "last_init_state";
    private static final String SKIP_RESET_SESSIONDATA = "skip_reset_sessiondata";
    private static final String IS_ACCESSCONTROL_REDIRECTION = "is_accesscontrol_redirection";


    // Other
    @Inject
    private Models _models;
    @Inject
    private FormService _formService;
    @Inject
    private AccessControlService _accessControlService;
    @Inject
    private FormsAsynchronousUploadHandler _formsAsynchronousUploadHandler;
    @Inject
    private SecurityTokenService _securityTokenService;
    @Inject
    @Named(BeanUtils.BEAN_CAPTCHA_SERVICE)
    private Instance<ICaptchaService> _captchaService;
    // Attributes
    private FormResponseManager _formResponseManager;
    private Step _currentStep;
    private StepDisplayTree _stepDisplayTree;
    private IBreadcrumb _breadcrumb;
    @Inject
    @Any
    private Instance<IBreadcrumb> _breadcrumbInstance;
    // The form whose inactive state has been bypassed (link of the back office): the bypass applies to this form only
    private int _nIdFormInactiveStateBypassed = FormsConstants.INCORRECT_ID;
    private boolean IsRequestComingFromAction = false;
    // the captchas passed by the response being filled in: the save requires all those the form displays
    private final CaptchaPassage _captchaPassage = new CaptchaPassage( );
    // the response whose summary was displayed: the summary saves this response only, never one started again since (init, other form, link)
    private FormResponseManager _summarizedResponseManager;

    /**
     * Return the default XPage with the list of all available Form
     *
     * @param request
     *            The HttpServletRequest
     * @return the list of all available forms
     */
    @View( value = VIEW_LIST_FORM, defaultView = true )
    public XPage getListFormView( HttpServletRequest request )
    {
        Locale locale = getLocale( request );
        List<Form> listFormsAll = FormHome.getFormList( );
        for ( Form form : listFormsAll )
        {
            FormsResponseUtils.populateFormWithLogoAndNumberResponse( form );
        }

        Models model = _models;
        model.put( MARK_FORM_LIST, listFormsAll );
        XPage xPage = getXPage( TEMPLATE_LIST_FORMS, locale );
        xPage.setTitle( I18nService.getLocalizedString( MESSAGE_LIST_FORMS_PAGETITLE, locale ) );
        xPage.setPathLabel( I18nService.getLocalizedString( MESSAGE_LIST_FORMS_PATHLABEL, locale ) );
        return xPage;
    }

    /**
     *
     * @param form
     *            the given Form
     * @param request
     *            The Http request
     * @throws UserNotSignedException
     *             Exception
     */
    private void checkAuthentication( Form form, HttpServletRequest request ) throws UserNotSignedException
    {
        try
        {
            checkMyLuteceAuthentification( form, request );
        }
        catch( UserNotSignedException e )
        {
            init( form.getId( ) );

            throw new UserNotSignedException( );
        }
    }

    /**
     * check if authentification
     *
     * @param form
     *            Form
     * @param request
     *            HttpServletRequest
     * @throws UserNotSignedException
     *             exception if the form requires an authentification and the user is not logged
     */
    private void checkMyLuteceAuthentification( Form form, HttpServletRequest request ) throws UserNotSignedException
    {
        // Try to register the user in case of external authentication
        if ( !SecurityService.isAuthenticationEnable( ) )
        {
            return;
        }
        if ( SecurityService.getInstance( ).isExternalAuthentication( ) )
        {
            // The authentication is external
            // Should register the user if it's not already done
            if ( SecurityService.getInstance( ).getRegisteredUser( request ) == null && SecurityService.getInstance( ).getRemoteUser( request ) == null
                    && form.isAuthentificationNeeded( ) )
            {
                // Authentication is required to access to the portal
                throw new UserNotSignedException( );
            }
        }
        else
        {
            // If portal authentication is enabled and user is null and the requested URL
            // is not the login URL, user cannot access to Portal
            if ( ( form.isAuthentificationNeeded( ) ) && ( SecurityService.getInstance( ).getRegisteredUser( request ) == null )
                    && !SecurityService.getInstance( ).isLoginUrl( request ) )
            {
                // Authentication is required to access to the portal
                throw new UserNotSignedException( );
            }
        }
    }

    /**
     *
     * @param request
     *            The Http request
     * @return the XPage
     *
     * @throws SiteMessageException
     *             Exception
     * @throws UserNotSignedException
     *             Exception
     */
    @View( value = VIEW_STEP, securityTokenAction = ACTION_SAVE_FORM_RESPONSE )
    public synchronized XPage getStepView( HttpServletRequest request ) throws SiteMessageException, UserNotSignedException
    {
        String paramInit = request.getParameter( FormsConstants.PARAMETER_INIT );
        if ( Boolean.parseBoolean( paramInit ) )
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
            // Throws Exception
            SiteMessageService.setMessage( request, FormsConstants.MESSAGE_ERROR_NO_STEP, SiteMessage.TYPE_ERROR );
            return null;
        }

        Form form = FormHome.findByPrimaryKey( _currentStep.getIdForm( ) );

        if ( form == null )
        {
            // The form was removed while its step was kept in the session
            init( FormsConstants.DEFAULT_ID_VALUE );
            SiteMessageService.setMessage( request, FormsConstants.MESSAGE_ERROR_NO_STEP, SiteMessage.TYPE_ERROR );
            return null;
        }

        checkAuthentication( form, request );

        LuteceUser user = SecurityService.getInstance( ).getRegisteredUser( request );

        if ( user != null && !(FormsResponseUtils.checkIfUserResponseForm( form, user.getName( ) ) ) )
        {
            SiteMessageService.setMessage( request, MESSAGE_ERROR_NOT_RESPONSE_AGAIN_FORM, SiteMessage.TYPE_ERROR );
        }
        if ( !(FormsResponseUtils.checkNumberMaxResponseForm( form ) ) )
        {
            SiteMessageService.setMessage( request, FormsConstants.MESSAGE_ERROR_NUMBER_MAX_RESPONSE_FORM, SiteMessage.TYPE_ERROR );
        }

        String strTitleForm = I18nService.getLocalizedString( FormsConstants.MESSAGE_STEP_TITLE, new String [ ] {
                form.getTitle( ), _currentStep.getTitle( )
        }, getLocale( request ) );
        String strPathForm = form.getTitle( );

        if ( !form.isActive( ) && bypassInactiveState( form, request ) )
        {
            addWarning( MESSAGE_WARNING_INACTIVE_STATE_BYPASSED, getLocale( request ) );
        }
        Models model = _models;
        if ( form.isActive( ) || bypassInactiveState( form, request ) )
        {
            if ( _breadcrumb == null )
            {
                _breadcrumb = _breadcrumbInstance.select( NamedLiteral.of( form.getBreadcrumbName( ) ) ).get( );
            }
            if(_formResponseManager != null && !_formResponseManager.getIsBackupResponseAlreadyInitiated() && _formResponseManager.getIsResponseLoadedFromBackup()) {
                _formResponseManager.setBackupResponseAlreadyInitiated(true);
            }
            initFormResponseManager( request, form );
            if ( _formResponseManager.getFormResponse( ).isFromSave( ) )
            {
                String strActionNextStep = request.getParameter( "action_" + ACTION_SAVE_STEP );
                String strActionAddIteration = request.getParameter( "action_" + ACTION_ADD_ITERATION );
                String strActionRemoveIteration = request.getParameter( "action_" + ACTION_REMOVE_ITERATION );
                if (strActionNextStep == null
                        && strActionAddIteration == null
                        && strActionRemoveIteration == null
                        && _formResponseManager.getCurrentStep() != null) {
                    _currentStep = _formResponseManager.getCurrentStep( );
                    _stepDisplayTree = new StepDisplayTree( _currentStep.getId( ), _formResponseManager.getFormResponse( ) );
                }
                Object [ ] args = {
                        _formResponseManager.getFormResponseUpdateDate(),
                };

                model.put( FormsConstants.MARK_INFO, I18nService.getLocalizedString( FormsConstants.MESSAGE_LOAD_BACKUP, args, getLocale( request ) ) );
            }

            if ( _stepDisplayTree == null || _currentStep.getId( ) != _stepDisplayTree.getStep( ).getId( ) )
            {
                _stepDisplayTree = new StepDisplayTree( _currentStep.getId( ), _formResponseManager.getFormResponse( ) );
                if(!_formResponseManager.getValidatedSteps().contains(_currentStep.getId())) {
                    _formResponseManager.add(_currentStep);
                }
            }

            if ( !_formResponseManager.getFormResponse( ).isFromSave( ) && !bypassInactiveState( form, request ) )
            {
                if ( request.getSession().getAttribute( IS_ACCESSCONTROL_REDIRECTION ) != null )
                {
                    request.setAttribute( SKIP_RESET_SESSIONDATA, true );
                    request.getSession( ).removeAttribute( IS_ACCESSCONTROL_REDIRECTION );
                }

                Boolean lastInitState = ( Boolean ) request.getSession( ).getAttribute( LAST_INIT_STATE );
                boolean isResetNeeded = Boolean.parseBoolean( paramInit ) && Boolean.TRUE.equals( lastInitState ) && request.getAttribute(SKIP_RESET_SESSIONDATA  ) == null;
                request.getSession( ).setAttribute( LAST_INIT_STATE, Boolean.parseBoolean( paramInit ) );

                if ( isResetNeeded )
                {
                	_accessControlService.cleanSessionData( request, form.getId( ), Form.RESOURCE_TYPE );
                }

                XPage accessControlPage = _accessControlService.doExecuteAccessControl( request, form.getId( ), Form.RESOURCE_TYPE,
                        _formResponseManager );
                if ( accessControlPage != null )
                {
                    request.getSession( ).setAttribute( IS_ACCESSCONTROL_REDIRECTION, true );
                    return accessControlPage;
                }
            }

            getFormStepModel( form, request, model );
        }
        else
        {
            if ( StringUtils.isNotEmpty( form.getUnavailableMessage( ) ) )
            {
                SiteMessageService.setCustomMessage( request, form.getUnavailableMessage( ), SiteMessage.TYPE_INFO );
            }
            else
            {
                SiteMessageService.setMessage( request, FormsConstants.MESSAGE_ERROR_INACTIVE_FORM, SiteMessage.TYPE_INFO );
            }
        }
        IsRequestComingFromAction = true;
        XPage xPage = getXPage( TEMPLATE_VIEW_STEP, getLocale( request ) );
        xPage.setTitle( strTitleForm );
        xPage.setPathLabel( strPathForm );
        return xPage;
    }

    /**
     * Does the request contain parameters to bypass the inactive state of the form
     *
     * @param form
     *            the forme
     * @param request
     *            thre request
     * @return <code>true</code> if the request contains valid bypass parameters, <code>false</code> otherwise
     */
    private boolean bypassInactiveState( Form form, HttpServletRequest request )
    {
        if ( _nIdFormInactiveStateBypassed == form.getId( ) )
        {
            return true;
        }
        String strTimestamp = request.getParameter( FormsConstants.PARAMETER_TIMESTAMP );
        String strToken = request.getParameter( FormsConstants.PARAMETER_TOKEN_BYPASS );
        if ( StringUtils.isBlank( strToken ) || !StringUtils.isNumeric( strTimestamp ) )
        {
            return false;
        }
        String refToken = FormsUtils.getInactiveBypassToken( form, strTimestamp );
        if ( !refToken.equals( strToken ) )
        {
            return false;
        }
        long now = new Date( ).getTime( );
        long timestampAge = now - Long.parseLong( strTimestamp );
        if ( timestampAge < 0 )
        {
            return false;
        }
        long lBypassDuration = AppPropertiesService.getPropertyLong( FormsConstants.PROPERTY_INACTIVE_BYPASS_DURATION_MILLISECONDS, 1000L * 60 * 30 ); // Half
        // hour
        // in
        // milliseconds
        if ( timestampAge <= lBypassDuration )
        {
            _nIdFormInactiveStateBypassed = form.getId( );
            return true;
        }
        return false;
    }
    /**
     * @param form
     *            The form to display
     * @param request
     *            The Http request
     * @param model
     *            The model for XPage
     */
    private void getFormStepModel( Form form, HttpServletRequest request, Models model )
    {
        Map<String, Object> modelForStep = _breadcrumb.getModelForCurrentStep( request, _formResponseManager );
        modelForStep.put( SecurityTokenService.MARK_TOKEN, _securityTokenService.getToken( request, ACTION_SAVE_FORM_RESPONSE ) );
        // Set whether the current form's responses are from a backed up save or not
        modelForStep.put( FormsConstants.MARK_HAS_BACKUP_RESPONSE, _formResponseManager.getFormResponse( ).isFromSave( ) );
        _stepDisplayTree.addModel( modelForStep );
        // The page shows the alert of a loaded backup with the button deleting the backup: it needs them too
        model.put( FormsConstants.MARK_HAS_BACKUP_RESPONSE, _formResponseManager.getFormResponse( ).isFromSave( ) );
        LuteceUser user = SecurityService.getInstance( ).getRegisteredUser( request );
        if ( user != null )
        {
            model.put( FormsConstants.MARK_USER, user );
        }

        FormsResponseUtils.populateFormWithLogoAndNumberResponse(form);
        model.put( FormsConstants.MARK_FORM, form );
        model.put( STEP_HTML_MARKER, HtmlMarkup.of( _stepDisplayTree.getCompositeHtml( request, _formResponseManager.findAllResponses( ), getLocale( request ), DisplayType.EDITION_FRONTOFFICE ) ) );
        model.put( FormsConstants.MARK_FORM_TOP_BREADCRUMB, HtmlMarkup.of( _breadcrumb.getTopHtml( request, _formResponseManager ) ) );
        model.put( FormsConstants.MARK_FORM_BOTTOM_BREADCRUMB, HtmlMarkup.of( _breadcrumb.getBottomHtml( request, _formResponseManager ) ) );
    }

    /**
     *
     * @param request
     *            The Http request
     * @return the XPage
     *
     * @throws SiteMessageException
     *             Exception
     * @throws UserNotSignedException
     */
    @Action( value = ACTION_PREVIOUS_STEP )
    public synchronized XPage doReturnStep( HttpServletRequest request ) throws SiteMessageException, UserNotSignedException
    {
        IsRequestComingFromAction = true;
        if ( !isPostedByThePage( request ) )
        {
            return getStepViewOnInvalidToken( request );
        }
        boolean bSessionLost = isSessionLost( );
        try
        {
            findFormFrom( request );
        }
        catch( FormNotFoundException e )
        {
            return getStepView(  request );
        }
        if ( bSessionLost )
        {
            addWarning( MESSAGE_WARNING_LOST_SESSION, getLocale( request ) );
            _currentStep = _formResponseManager.getCurrentStep( );
            return  getStepView(  request );
        }
        if ( !isFormSessionValid( request ) )
        {
            addWarning( MESSAGE_WARNING_INVALID_FORM_SESSION, getLocale( request ) );
            return getStepView( request );
        }
        try
        {
            // The condition below : We don't want to fill the FormResponseManager when just logged in with response made when user wasn't logged in
            //for exemple in case you are at step 2, you log in and you have to go back to step 1 that you already saved in backup
            if(_formResponseManager.getIsBackupResponseAlreadyInitiated() && _formResponseManager.getIsResponseLoadedFromBackup()
                    || !_formResponseManager.getIsResponseLoadedFromBackup() && _formResponseManager.getFormResponse().getCreation() != null) {
                FormsResponseUtils.fillResponseManagerWithResponses(request, false, _formResponseManager, _stepDisplayTree.getQuestions(), false);
            }
        }
        catch( QuestionValidationException exception )
        {
            return getStepView(  request );
        }
        _formResponseManager.popStep();
        _currentStep = _formResponseManager.getCurrentStep();
        try {
            _stepDisplayTree = new StepDisplayTree(_currentStep.getId(), _formResponseManager.getFormResponse());
        } catch (Exception e) {
            LOGGER.error( "The step {} of the form response in progress cannot be displayed", _currentStep.getId( ), e );
            return getStepView(  request );
        }

        return  getStepView(  request );
    }

    /**
     *
     * @param request
     *            The Http request
     * @return the XPage
     *
     * @throws SiteMessageException
     *             Exception
     * @throws UserNotSignedException
     */
    @Action( value = ACTION_GO_TO_STEP )
    public synchronized XPage doGoToStep( HttpServletRequest request ) throws SiteMessageException, UserNotSignedException
    {
        IsRequestComingFromAction = true;
        if ( !isPostedByThePage( request ) )
        {
            return getStepViewOnInvalidToken( request );
        }

        boolean bSessionLost = isSessionLost( );

        try
        {
            findFormFrom( request );
        }
        catch( FormNotFoundException e )
        {
            return getStepView(  request );
        }

        if ( bSessionLost )
        {
            addWarning( MESSAGE_WARNING_LOST_SESSION, getLocale( request ) );
            return getStepView(  request );
        }
        if ( !isFormSessionValid( request ) )
        {
            addWarning( MESSAGE_WARNING_INVALID_FORM_SESSION, getLocale( request ) );
            return getStepView( request );
        }
        try
        {
            FormsResponseUtils.fillResponseManagerWithResponses( request, false, _formResponseManager, _stepDisplayTree.getQuestions( ), false );
        }
        catch( QuestionValidationException e )
        {
            // this cannot happen because the validation is not performed
        }

        int nIndexStep = NumberUtils.toInt( request.getParameter( FormsConstants.PARAMETER_ACTION_GO_TO_STEP ), FormsConstants.INCORRECT_ID );

        _currentStep = _formResponseManager.goTo( nIndexStep );

        _stepDisplayTree = new StepDisplayTree( _currentStep.getId( ), _formResponseManager.getFormResponse( ) );

        return getStepView(  request );
    }

    /**
     * Gives the summary page
     *
     * @param request
     *            The request
     * @return the summary page
     * @throws SiteMessageException
     *             if there is an error during the page generation
     * @throws UserNotSignedException
     */
    @Action( value = ACTION_FORM_RESPONSE_SUMMARY )
    public synchronized XPage doFormResponseSummary( HttpServletRequest request ) throws SiteMessageException, UserNotSignedException
    {
        IsRequestComingFromAction = true;
        if ( !isPostedByThePage( request ) )
        {
            return getStepViewOnInvalidToken( request );
        }
        Form form = null;
        try
        {
            boolean bSessionLost = isSessionLost( );
            form = findFormFrom( request );
            if ( bSessionLost )
            {
                addWarning( MESSAGE_WARNING_LOST_SESSION, getLocale( request ) );
                return getStepView(  request );
            }
            if ( !isFormSessionValid( request ) )
            {
                addWarning( MESSAGE_WARNING_INVALID_FORM_SESSION, getLocale( request ) );
                return getStepView( request );
            }
            FormsResponseUtils.fillResponseManagerWithResponses( request, true, _formResponseManager, _stepDisplayTree.getQuestions( ), false );
            boolean needValidation = isCaptchaDisplayedOnSubmittedStep( form );
            if ( isCaptchaKO( request, needValidation ) )
            {
                addWarning( MESSAGE_WARNING_CAPTCHA, getLocale( request ) );
                return getStepView(  request );
            }
            passCaptchaOfSubmittedStep( form, needValidation );
        }
        catch( FormNotFoundException | QuestionValidationException exception )
        {
            return  getStepView(  request );
        }

        _summarizedResponseManager = _formResponseManager;
        return getFormResponseSummaryPage( request, form );
    }

    private XPage getFormResponseSummaryPage( HttpServletRequest request, Form form )
    {
        if ( form.isCountResponses( ) )
        {
            form.setCurrentNumberResponse( FormHome.getNumberOfResponseForms( form.getId( ) ) );
        }

        Models model = buildModelForSummary( form, request );
        model.put( FormsConstants.MARK_ID_FORM, form.getId( ) );
        model.put( FormsConstants.MARK_FORM, form );

        boolean displayCaptcha = _captchaService.isResolvable( ) && form.isCaptchaRecap( );
        model.put( MARK_DISPLAY_CAPTCHA, displayCaptcha );

        if ( displayCaptcha )
        {
            model.put( MARK_CAPTCHA, HtmlMarkup.of( _captchaService.get( ).getHtmlCode( ) ) );
        }
        model.put( SecurityTokenService.MARK_TOKEN, _securityTokenService.getToken( request, ACTION_SAVE_FORM_RESPONSE ) );
        String strTitleForm = I18nService.getLocalizedString( FormsConstants.MESSAGE_SUMMARY_TITLE, new String [ ] {
                form.getTitle( )
        }, getLocale( request ) );

        XPage xPage = getXPage( TEMPLATE_VIEW_FORM_RESPONSE_SUMMARY, getLocale( request ) );
        xPage.setTitle( strTitleForm );
        xPage.setPathLabel( form.getTitle( ) );

        return xPage;
    }

    /**
     * Builds the model for the summary page
     *
     * @param request
     *            the request
     * @return the model
     */
    private Models buildModelForSummary( Form form, HttpServletRequest request )
    {
        if ( bypassInactiveState( form, request ) )
        {
            addWarning( MESSAGE_WARNING_INACTIVE_STATE_BYPASSED, getLocale( request ) );
        }
        Models mapFormResponseSummaryModel = _models;

        List<Step> listValidatedStep = _formResponseManager.getValidatedSteps( );

        List<String> listStepHtml = FormsResponseUtils.buildStepsHtml( request, listValidatedStep, _formResponseManager, true );
        mapFormResponseSummaryModel.put( MARK_LIST_SUMMARY_STEP_DISPLAY, HtmlMarkup.ofAll( listStepHtml ) );
        return mapFormResponseSummaryModel;
    }

    /**
     *
     * @param request
     *            The Http request
     * @return the XPage
     *
     * @throws SiteMessageException
     *             Exception
     * @throws UserNotSignedException
     *             Exception
     */
    @Action( value = ACTION_SAVE_FORM_RESPONSE )
    public synchronized XPage doSaveFormResponse( HttpServletRequest request ) throws SiteMessageException, UserNotSignedException, AccessDeniedException
    {
        IsRequestComingFromAction = true;
        if ( !_securityTokenService.validate( request, ACTION_SAVE_FORM_RESPONSE ) )
        {
            return getStepViewOnInvalidToken( request );
        }
        Form form = null;
        try
        {
            boolean bSessionLost = isSessionLost( );
            form = findFormFrom( request );
            if ( bSessionLost )
            {
                addWarning( MESSAGE_WARNING_LOST_SESSION, getLocale( request ) );
                return getStepView(  request );
            }
            if ( !isFormSessionValid( request ) )
            {
                addWarning( MESSAGE_WARNING_INVALID_FORM_SESSION, getLocale( request ) );
                return getStepView( request );
            }
            FormsResponseUtils.fillResponseManagerWithResponses( request, true, _formResponseManager, _stepDisplayTree.getQuestions( ), false );
            boolean needValidation = isCaptchaDisplayedOnSubmittedStep( form );
            if ( isCaptchaKO( request, needValidation ) )
            {
                addWarning( MESSAGE_WARNING_CAPTCHA, getLocale( request ) );
                return getStepView(  request );
            }
            passCaptchaOfSubmittedStep( form, needValidation );
        }
        catch( FormNotFoundException | QuestionValidationException exception )
        {
            return redirectView( request, VIEW_STEP );
        }

        return doSaveResponse( request, form );
    }

    /**
     *
     * @param request
     *            The Http request
     * @return the XPage
     *
     * @throws SiteMessageException
     *             Exception
     * @throws UserNotSignedException
     *             Exception
     * @throws AccessDeniedException
     */
    @Action( value = ACTION_SAVE_FORM_RESPONSE_SUMMARY )
    public synchronized XPage doSaveFormResponseSummary( HttpServletRequest request ) throws SiteMessageException, UserNotSignedException, AccessDeniedException
    {
        IsRequestComingFromAction = true;
        // CSRF Token control
        if ( !_securityTokenService.validate( request, ACTION_SAVE_FORM_RESPONSE ) )
        {
            return getStepViewOnInvalidToken( request );
        }
        Form form = null;
        try
        {
            boolean bSessionLost = isSessionLost( );
            form = findFormFrom( request );
            if ( bSessionLost )
            {
                addWarning( MESSAGE_WARNING_LOST_SESSION, getLocale( request ) );
                return  getStepView(  request );
            }
            if ( !isFormSessionValid( request ) )
            {
                addWarning( MESSAGE_WARNING_INVALID_FORM_SESSION, getLocale( request ) );
                return getStepView( request );
            }
            boolean needValidation = form.isCaptchaRecap( );
            if ( isCaptchaKO( request, needValidation ) )
            {
                addWarning( MESSAGE_WARNING_CAPTCHA, getLocale( request ) );
                return getFormResponseSummaryPage( request, form );
            }
            if ( needValidation )
            {
                _captchaPassage.pass( CaptchaPassage.Place.SUMMARY );
            }
            if ( _summarizedResponseManager == null || _summarizedResponseManager != _formResponseManager )
            {
                // The response being filled in is not the one whose summary was displayed (started again since, e.g. by a link): it is shown,
                // never saved without its summary
                LOGGER.debug( "Form {}: response not saved, the summary displayed is not the one of the response being filled in", form.getId( ) );
                return getStepView( request );
            }
            if ( !_formResponseManager.hasResponsesForMandatoryQuestions( _formResponseManager.getCurrentStep( ), _stepDisplayTree.getQuestions( ) ) )
            {
                // Posted without going through the summary: the responses of the current step have never been collected nor validated
                LOGGER.debug( "Form {}: response not saved, its current step was not submitted", form.getId( ) );
                return getStepView( request );
            }
        }
        catch( FormNotFoundException exception )
        {
            return getStepView(  request );
        }

        return doSaveResponse( request, form );
    }

    /**
     * Tells whether a request that writes the values of the page in the response being filled in (previous step, go to a step, summary, add
     * or remove an iteration, upload) was posted by the page: a POST carrying the security token of the page. A link or a form of another site
     * can not change the response of a visitor
     *
     * @param request
     *            the request
     * @return true if the request is a POST with the token of the page (the token is spent, the page sent back carries a new one)
     */
    private boolean isPostedByThePage( HttpServletRequest request )
    {
        return "POST".equalsIgnoreCase( request.getMethod( ) ) && _securityTokenService.validate( request, ACTION_SAVE_FORM_RESPONSE );
    }

    /**
     * Redisplays the current step when the security token of the posted page is invalid or expired (back button, page posted twice, form opened in two
     * tabs): the user posts the step again with a new token, instead of getting an error page
     *
     * @param request
     *            The request
     * @return the step view with a warning
     * @throws SiteMessageException
     *             if there is an error during the page generation
     * @throws UserNotSignedException
     *             if the user is not signed in
     */
    private XPage getStepViewOnInvalidToken( HttpServletRequest request ) throws SiteMessageException, UserNotSignedException
    {
        LOGGER.debug( "FormXPage: {}", MESSAGE_ERROR_TOKEN );
        addWarning( MESSAGE_WARNING_INVALID_TOKEN, getLocale( request ) );

        return getStepView( request );
    }

    private XPage doSaveResponse( HttpServletRequest request, Form form ) throws SiteMessageException, UserNotSignedException
    {
        _currentStep = _formResponseManager.getCurrentStep( );
        // The single captcha gate of the save, whatever the action: every captcha the form displays on the way must have been passed by this
        // response. It comes before the validation of the responses: the controls checked only on save (e.g. "unique value") answer only a
        // submission that passed the captchas
        if ( !_captchaPassage.isComplete( form, _captchaService.isResolvable( ) ) )
        {
            addWarning( MESSAGE_WARNING_CAPTCHA, getLocale( request ) );
            return getStepView( request );
        }
        // The captchas passed are consumed by this submission, saved or refused by the validation: a value refused by a control checked on
        // save is submitted again with the captchas solved again
        _captchaPassage.consume( _currentStep.isInitial( ) );
        if ( !_formResponseManager.validateFormResponses( ) )
        {
            _stepDisplayTree = new StepDisplayTree( _currentStep.getId( ), _formResponseManager.getFormResponse( ) );
            return getStepView(  request );
        }
        if ( !_currentStep.isFinal( ) )
        {

            _stepDisplayTree = new StepDisplayTree( _currentStep.getId( ), _formResponseManager.getFormResponse( ) );
            addError( FormsConstants.MESSAGE_ERROR_STEP_NOT_FINAL, getLocale( request ) );
            return getStepView(  request );
        }

        saveFormResponse( form, request );
        if ( bypassInactiveState( form, request ) )
        {
            addWarning( MESSAGE_WARNING_INACTIVE_STATE_BYPASSED, getLocale( request ) );
        }
        Models model = _models;

        model.put( FormsConstants.PARAMETER_ID_FORM, form.getId( ) );

        FormMessage formMessage = FormMessageHome.findByForm( form.getId( ) );
        boolean bIsEndMessageDisplayed = formMessage.getEndMessageDisplay( );
        String strBackUrl = getBackUrl( request, form, bIsEndMessageDisplayed, _formResponseManager.getFormResponse( ) );
        // The step view refuses a form whose maximum number of responses is reached: the user who has just sent the last allowed response is
        // not sent there, but gets the default confirmation
        boolean bConfirmLastResponse = !bIsEndMessageDisplayed && !FormsUtils.isSafeReturnUrl( form.getReturnUrl( ) )
                && !isBackToFormResponse( request, form, bIsEndMessageDisplayed, _formResponseManager.getFormResponse( ) )
                && !FormsResponseUtils.checkNumberMaxResponseForm( form );
        initAfterSave( request );

        if ( formMessage.getEndMessageDisplay( ) )
        {
            model.put( FormsConstants.MARK_INFO, formMessage.getEndMessage( ) );
            if( StringUtils.isNotBlank(formMessage.getLabelEndMessageButton( ) ) )
            {
                model.put( FormsConstants.MARK_LABEL_BUTTON, formMessage.getLabelEndMessageButton( ) );
            }

        }
        else if ( bConfirmLastResponse )
        {
            model.put( FormsConstants.MARK_INFO, I18nService.getLocalizedString( MESSAGE_FORM_SUBMITTED, getLocale( request ) ) );
        }
        else
        {
            return redirect( request, strBackUrl );
        }

        model.put( FormsConstants.PARAMETER_BACK_URL, strBackUrl );

        XPage xPage = getXPage( TEMPLATE_FORM_SUBMITTED, getLocale( request ) );
        xPage.setTitle( form.getTitle( ) );
        xPage.setPathLabel( form.getTitle( ) );
        return xPage;
    }

    /**
     * Finds the form from the specified request
     *
     * @param request
     *            the request
     * @return the found form, or {@code null} if not found
     * @throws FormNotFoundException
     *             if the form is not found
     * @throws SiteMessageException
     *             if the form is not accessible
     */
    private Form findFormFrom( HttpServletRequest request ) throws FormNotFoundException, SiteMessageException
    {
        Form form = null;

        if ( _currentStep == null )
        {
            int nIdForm = NumberUtils.toInt( request.getParameter( FormsConstants.PARAMETER_ID_FORM ), FormsConstants.INCORRECT_ID );

            if ( nIdForm != FormsConstants.INCORRECT_ID )
            {
                form = FormHome.findByPrimaryKey( nIdForm );

                if ( form == null )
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

            if ( form == null )
            {
                // The form was removed while its step was kept in the session
                init( FormsConstants.DEFAULT_ID_VALUE );
                throw new FormNotFoundException( );
            }
        }

        if ( !form.isActive( ) && !bypassInactiveState( form, request ) )
        {
            if ( StringUtils.isNotEmpty( form.getUnavailableMessage( ) ) )
            {
                SiteMessageService.setCustomMessage( request, form.getUnavailableMessage( ), SiteMessage.TYPE_INFO );
            }
            else
            {
                SiteMessageService.setMessage( request, FormsConstants.MESSAGE_ERROR_INACTIVE_FORM, SiteMessage.TYPE_INFO );
            }
        }
        checkAccessControlPassed( request, form );
        return form;
    }

    /**
     * The actions of a form protected by an access control are only accepted once the visitor has passed it, as the display of a step requires
     * (a response loaded from a backup is exempted, as on the step view)
     *
     * @param request
     *            The Http request
     * @param form
     *            The form
     * @throws SiteMessageException
     *             if the access control of the form has not been passed
     */
    private void checkAccessControlPassed( HttpServletRequest request, Form form ) throws SiteMessageException
    {
        if ( !_accessControlService.isAvailable( ) || bypassInactiveState( form, request )
                || ( _formResponseManager != null && _formResponseManager.getFormResponse( ).isFromSave( ) )
                || _accessControlService.findAccessControlForResource( form.getId( ), Form.RESOURCE_TYPE ) == -1 )
        {
            return;
        }
        AccessControlSessionData sessionData = ( request.getSession( false ) != null )
                ? (AccessControlSessionData) request.getSession( false ).getAttribute( AccessControlSessionData.getSessionKey( form.getId( ), Form.RESOURCE_TYPE ) )
                : null;
        if ( sessionData == null || !sessionData.isAccessControlResult( ) )
        {
            UrlItem url = new UrlItem( AppPathService.getPortalUrl( ) );
            url.addParameter( MVCUtils.PARAMETER_PAGE, XPAGE_NAME );
            url.addParameter( MVCUtils.PARAMETER_VIEW, VIEW_STEP );
            url.addParameter( FormsConstants.PARAMETER_ID_FORM, form.getId( ) );
            url.addParameter( FormsConstants.PARAMETER_INIT, String.valueOf( true ) );
            SiteMessageService.setMessage( request, MESSAGE_ERROR_ACCESS_CONTROL_NOT_PASSED, SiteMessage.TYPE_STOP, url.getUrl( ) );
        }
    }

    /**
     * Tells whether the back URL after a save, when the form has no safe return URL, is the view of the saved response
     *
     * @param request
     *            The Http request
     * @param form
     *            The Form
     * @param bIsEndMessageDisplayed
     *            {@code true} if the end message is displayed, {@code false} otherwise
     * @param formResponse
     *            The saved form response
     * @return {@code true} for the view of the saved response, {@code false} for the step view of the form
     */
    private boolean isBackToFormResponse( HttpServletRequest request, Form form, boolean bIsEndMessageDisplayed, FormResponse formResponse )
    {
        return form.isAuthentificationNeeded( ) && !bIsEndMessageDisplayed && canSeeFormResponse( request, form, formResponse );
    }

    /**
     *
     * @param request
     *            The Http request
     * @param form
     *            The Form
     * @param bIsEndMessageDisplayed
     *            {@code true} if the end message is displayed, {@code false} otherwise
     * @param formResponse
     *            The saved form response
     * @return the back URL
     */
    private String getBackUrl( HttpServletRequest request, Form form, boolean bIsEndMessageDisplayed, FormResponse formResponse )
    {
        if ( FormsUtils.isSafeReturnUrl( form.getReturnUrl( ) ) )
        {
            return form.getReturnUrl( );
        }
        else if ( isBackToFormResponse( request, form, bIsEndMessageDisplayed, formResponse ) )
        {
            UrlItem url = new UrlItem( AppPathService.getBaseUrl( request ) + AppPathService.getPortalUrl( ) );
            url.addParameter( MVCUtils.PARAMETER_PAGE, FormResponseXPage.XPAGE_NAME );
            url.addParameter( MVCUtils.PARAMETER_VIEW, FormResponseXPage.VIEW_FORM_RESPONSE );
            url.addParameter( FormsConstants.PARAMETER_ID_RESPONSE, formResponse.getId( ) );
            url.addParameter( FormsConstants.PARAMETER_ACTION_SUCCESS, "true" );

            return url.getUrl( );
        }
        else
        {
            UrlItem url = null;

            if ( bIsEndMessageDisplayed )
            {
                url = new UrlItem( getViewFullUrl( VIEW_STEP ) );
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
     * Checks that the saved form response can be displayed to the current user
     *
     * @param request
     *            The Http request
     * @param form
     *            The Form
     * @param formResponse
     *            The saved form response
     * @return true if the user can see the form response
     */
    private boolean canSeeFormResponse( HttpServletRequest request, Form form, FormResponse formResponse )
    {
        if ( formResponse == null || formResponse.getId( ) <= 0 )
        {
            return false;
        }

        LuteceUser user = SecurityService.getInstance( ).getRegisteredUser( request );

        return formResponse.isPublished( ) || FormsResponseUtils.isAuthorized( formResponse, user, form );
    }

    /**
     *
     * @param request
     *            The Http request
     * @return the XPage
     *
     * @throws SiteMessageException
     *             Exception
     * @throws UserNotSignedException
     *             Exception
     * @throws AccessDeniedException
     */
    @Action( value = ACTION_SAVE_STEP )
    public synchronized XPage doSaveStep( HttpServletRequest request ) throws SiteMessageException, UserNotSignedException, AccessDeniedException
    {
        // CSRF Token control
        if ( !_securityTokenService.validate( request, ACTION_SAVE_FORM_RESPONSE ) )
        {
            // if you go to step 2, then you log in (as you didn't save any backup), the token is invalided
            // why are we here as we didn't try to save any backup ? So instead of throwing the error, we redirect.
            LOGGER.debug( "FormXPage: {}", MESSAGE_ERROR_TOKEN );
            _currentStep = null;
            return getStepView(  request );
        }

        try
        {
            boolean bSessionLost = isSessionLost( );
            Form form = findFormFrom( request );
            if ( bSessionLost )
            {
                addWarning( MESSAGE_WARNING_LOST_SESSION, getLocale( request ) );
                return getStepView(  request );
            }
            if ( !isFormSessionValid( request ) )
            {
                addWarning( MESSAGE_WARNING_INVALID_FORM_SESSION, getLocale( request ) );
                return getStepView( request );
            }
            if(_formResponseManager.getCurrentStep() == null) {
                _formResponseManager.add(StepHome.getInitialStep(form.getId()));
            }
            FormsResponseUtils.fillResponseManagerWithResponses( request, true, _formResponseManager, _stepDisplayTree.getQuestions( ), false );
            boolean needValidation = _currentStep.isInitial( ) && form.isCaptchaStepInitial( );
            if ( isCaptchaKO( request, needValidation ) )
            {
                addWarning( MESSAGE_WARNING_CAPTCHA, getLocale( request ) );
                return getStepView(  request );
            }
            if ( needValidation )
            {
                _captchaPassage.pass( CaptchaPassage.Place.INITIAL_STEP );
            }
        }
        catch( FormNotFoundException | QuestionValidationException exception )
        {
            return getStepView(  request );
        }

        List<String> errorList = new ArrayList<>( );

        Step currentStep = FormsResponseUtils.getNextStep( _currentStep.getId( ), errorList, _formResponseManager, getLocale( request ) );
        _currentStep = currentStep != null ? currentStep : _currentStep;

        if ( currentStep == null )
        {
            SiteMessageService.setMessage( request, MESSAGE_ERROR_CONTROL, new Object [ ] {
                    errorList.stream( ).collect( Collectors.joining( ) )
            }, null, null, null, SiteMessage.TYPE_ERROR, null, getViewFullUrl( VIEW_STEP ) );
        }
        IsRequestComingFromAction = true;
        return getStepView(  request );
    }

    /**
     * Tells whether the step submitted with the response (or to go to the summary) displayed a captcha: the final step with the captcha of the
     * final step, or the initial step with the captcha of the initial step (a form with one step, initial and final, has no next step button:
     * its captcha of the initial step is checked here)
     *
     * @param form
     *            the form
     * @return true if the captcha must be checked
     */
    private boolean isCaptchaDisplayedOnSubmittedStep( Form form )
    {
        Step step = _formResponseManager.getCurrentStep( );

        return form.isCaptchaStepFinal( ) || ( ( step != null ) && step.isInitial( ) && form.isCaptchaStepInitial( ) );
    }

    /**
     * Records the captcha of the submitted step once it is validated: the final step captcha, and the initial step captcha of a step that is
     * both initial and final (a single captcha is displayed for both)
     *
     * @param form
     *            the form
     * @param bValidated
     *            true if a captcha was checked and is valid
     */
    private void passCaptchaOfSubmittedStep( Form form, boolean bValidated )
    {
        if ( !bValidated )
        {
            return;
        }
        Step step = _formResponseManager.getCurrentStep( );
        if ( form.isCaptchaStepFinal( ) )
        {
            _captchaPassage.pass( CaptchaPassage.Place.FINAL_STEP );
        }
        if ( ( step != null ) && step.isInitial( ) && form.isCaptchaStepInitial( ) )
        {
            _captchaPassage.pass( CaptchaPassage.Place.INITIAL_STEP );
        }
    }

    private boolean isCaptchaKO( HttpServletRequest request, boolean needValidation )
    {
        if ( !needValidation )
        {
            return false;
        }
        return _captchaService.isResolvable( ) ? !_captchaService.get( ).validate( request ) : false;
    }

    /**
     *
     * @param request
     *            The Http request
     * @return the XPage
     *
     * @throws SiteMessageException
     *             Exception
     * @throws UserNotSignedException
     *             Exception
     */
    @Action( value = ACTION_SAVE_FOR_BACKUP )
    public synchronized XPage doSaveForBackup( HttpServletRequest request ) throws SiteMessageException, UserNotSignedException, AccessDeniedException
    {
        IsRequestComingFromAction = true;
        if ( !_securityTokenService.validate( request, ACTION_SAVE_FORM_RESPONSE ) )
        {
            return getStepViewOnInvalidToken( request );
        }

        Form form = null;
        try
        {

            boolean bSessionLost = isSessionLost( );
            form = findFormFrom( request );
            if ( bSessionLost )
            {
                addWarning( MESSAGE_WARNING_LOST_SESSION, getLocale( request ) );
                return getStepView(  request );
            }
            if ( !isFormSessionValid( request ) )
            {
                addWarning( MESSAGE_WARNING_INVALID_FORM_SESSION, getLocale( request ) );
                return getStepView( request );
            }
        }
        catch( FormNotFoundException exception )
        {
            return getStepView(  request );
        }

        checkAuthentication( form, request );

        if(form.isBackupEnabled())
        {

        if(_formResponseManager.getCurrentStep() == null) {
            _formResponseManager.add(StepHome.getInitialStep(form.getId()));
        }
        try
        {
            FormsResponseUtils.fillResponseManagerWithResponses( request, false, _formResponseManager, _stepDisplayTree.getQuestions( ), false );
        }
        catch( QuestionValidationException e )
        {
            return getStepView(  request );
        }

        LuteceUser user = SecurityService.isAuthenticationEnable( ) ? SecurityService.getInstance( ).getRegisteredUser( request ) : null;
        if ( user == null )
        {
            // A draft belongs to a signed in user: an anonymous user is asked to sign in (the answers stay in the session)
            if ( SecurityService.isAuthenticationEnable( ) )
            {
                throw new UserNotSignedException( );
            }
            addError( MESSAGE_ERROR_BACKUP_NEEDS_AUTHENTICATION, getLocale( request ) );
            return getStepView( request );
        }
        FormResponse formResponse = _formResponseManager.getFormResponse( );
        formResponse.setGuid( user.getName( ) );
        formResponse.setUpdateStatus(Timestamp.valueOf(LocalDateTime.now()));

        try
        {
            _formService.saveFormForBackup( formResponse );
        }
        catch( FormResponseAlreadySubmittedException e )
        {
            // The draft has been submitted or reset from another window or device
            SiteMessageService.setMessage( request, FormsConstants.MESSAGE_ERROR_ALREADY_SUBMITTED, SiteMessage.TYPE_ERROR );
        }
        catch( AppException e )
        {
            // The backup has been rolled back : tell the user rather than let them believe it was saved
            LOGGER.error( "Unable to save the backup of the form {}. The backup has been rolled back.", form.getId( ), e );
            SiteMessageService.setMessage( request, FormsConstants.MESSAGE_ERROR_SAVING_FORM_RESPONSE, SiteMessage.TYPE_ERROR );
        }

        _formResponseManager.setFormResponseUpdateDate( formResponse.getUpdateStatus( ) );
        _formResponseManager.setIsResponseLoadedFromBackup(false);
        }
        return getStepView(  request );
    }

    /**
     * Removes Backup
     *
     * @param request
     *            The Http request
     * @return the XPage
     *
     * @throws SiteMessageException
     *             Exception
     * @throws UserNotSignedException
     *             Exception
     */
    @Action( value = ACTION_RESET_BACKUP )
    public synchronized XPage doResetBackup( HttpServletRequest request ) throws SiteMessageException, UserNotSignedException
    {
        IsRequestComingFromAction = true;
        // CSRF Token control
        if ( !_securityTokenService.validate( request, ACTION_SAVE_FORM_RESPONSE ) )
        {
            LOGGER.debug( "FormXPage: {}", MESSAGE_ERROR_TOKEN );
            return getStepView(  request );
        }
        if ( !isFormSessionValid( request ) )
        {
            addWarning( MESSAGE_WARNING_INVALID_FORM_SESSION, getLocale( request ) );
            return getStepView( request );
        }
        Form form = null;

        try
        {
            form = findFormFrom( request );
        }
        catch( FormNotFoundException exception )
        {
            return getStepView(  request );
        }

        checkAuthentication( form, request );

        FormResponse formResponse = _formResponseManager.getFormResponse( );

        _formService.removeFormBackup( formResponse );
        _formsAsynchronousUploadHandler.removeSessionFiles( request.getSession( ) );
        _formResponseManager = null;

        init( form.getId( ) );

        return getStepView(  request );
    }

    /**
     * Adds an iteration
     *
     * @param request
     *            the request
     * @return the XPage
     * @throws SiteMessageException
     *             if there is an error during the iteration
     * @throws UserNotSignedException
     *             if the user is not signed in
     */
    @Action( value = ACTION_ADD_ITERATION )
    public synchronized XPage doAddIteration( HttpServletRequest request ) throws SiteMessageException, UserNotSignedException
    {
        IsRequestComingFromAction = true;
        if ( !isPostedByThePage( request ) )
        {
            return getStepViewOnInvalidToken( request );
        }

        try
        {
            boolean bSessionLost = isSessionLost( );
            findFormFrom( request );
            if ( bSessionLost )
            {
                addWarning( MESSAGE_WARNING_LOST_SESSION, getLocale( request ) );
                return getStepView(  request );
            }
            if ( !isFormSessionValid( request ) )
            {
                addWarning( MESSAGE_WARNING_INVALID_FORM_SESSION, getLocale( request ) );
                return getStepView( request );
            }
            FormsResponseUtils.fillResponseManagerWithResponses( request, false, _formResponseManager, _stepDisplayTree.getQuestions( ), false );
        }
        catch( FormNotFoundException | QuestionValidationException exception )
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
     * @throws SiteMessageException
     *             if there is an error during the iteration
     * @throws UserNotSignedException
     *             if the user is not signed in
     */
    @Action( value = ACTION_REMOVE_ITERATION )
    public synchronized XPage doRemoveIteration( HttpServletRequest request ) throws SiteMessageException, UserNotSignedException
    {
        IsRequestComingFromAction = true;
        if ( !isPostedByThePage( request ) )
        {
            return getStepViewOnInvalidToken( request );
        }

        try
        {
            boolean bSessionLost = isSessionLost( );
            findFormFrom( request );
            if ( bSessionLost )
            {
                addWarning( MESSAGE_WARNING_LOST_SESSION, getLocale( request ) );
                return getStepView(  request );
            }
            if ( !isFormSessionValid( request ) )
            {
                addWarning( MESSAGE_WARNING_INVALID_FORM_SESSION, getLocale( request ) );
                return getStepView( request );
            }
            FormsResponseUtils.fillResponseManagerWithResponses( request, false, _formResponseManager, _stepDisplayTree.getQuestions( ), false );
        }
        catch( FormNotFoundException | QuestionValidationException exception )
        {
            return getStepView(  request );
        }

        String strIterationInfo = request.getParameter( FormsConstants.PARAMETER_ACTION_PREFIX + ACTION_REMOVE_ITERATION );

        // <id of the group>_<index of the iteration>: a malformed value removes nothing, the group checks the index
        String [ ] arrayIterationInfo = StringUtils.split( strIterationInfo, FormsConstants.SEPARATOR_UNDERSCORE );

        if ( arrayIterationInfo != null && arrayIterationInfo.length == 2 )
        {
            int nIdGroupParent = NumberUtils.toInt( arrayIterationInfo [0], FormsConstants.INCORRECT_ID );
            int nIndexIteration = NumberUtils.toInt( arrayIterationInfo [1], FormsConstants.INCORRECT_ID );

            _stepDisplayTree.removeIteration( request, nIdGroupParent, nIndexIteration );
        }

        return getStepView(  request );
    }

    /**
     * Synchronous upload process to fill the form.
     *
     * @param request
     *            the request
     * @return the XPage
     * @throws SiteMessageException
     *             if there is an error during the iteration
     * @throws UserNotSignedException
     *             if the user is not signed in
     */
    @Action( value = ACTION_UPLOAD )
    public synchronized XPage doSynchronousUploadDocument( HttpServletRequest request ) throws SiteMessageException, UserNotSignedException
    {
        IsRequestComingFromAction = true;
        if ( !isPostedByThePage( request ) )
        {
            return getStepViewOnInvalidToken( request );
        }

        boolean bSessionLost = isSessionLost( );
        if ( bSessionLost )
        {
            addWarning( MESSAGE_WARNING_LOST_SESSION, getLocale( request ) );
            return getStepView(  request );
        }
        if ( !isFormSessionValid( request ) )
        {
            addWarning( MESSAGE_WARNING_INVALID_FORM_SESSION, getLocale( request ) );
            return getStepView( request );
        }

        String error = null;
        String strFlagAsynchrounous = request.getParameter( "action_" + ACTION_UPLOAD );
        boolean isUpload = strFlagAsynchrounous.startsWith( FormsAsynchronousUploadHandler.getUploadFormsSubmitPrefix( ) );
        Map<String, String [ ]> extraParams = new TreeMap<>( );
        extraParams.put( strFlagAsynchrounous, new String [ ] {
                strFlagAsynchrounous
        } );
        HttpServletRequest wrappedRequest = new SynchronousHttpServletRequestWrapper( (MultipartHttpServletRequest) request, extraParams );
        String strAttributeName = _formsAsynchronousUploadHandler.getUploadAction( wrappedRequest ).substring( _formsAsynchronousUploadHandler.getUploadSubmitPrefix( ).length( ) );

        if ( isUpload )
        {

            MultipartHttpServletRequest multipartRequest = (MultipartHttpServletRequest) request;
            List<MultipartItem> fileUploaded = multipartRequest.getFileList( strAttributeName );
            error = _formsAsynchronousUploadHandler.canUploadFiles( wrappedRequest, strAttributeName, fileUploaded, getLocale( request ) );
        }

        try
        {

            FormsResponseUtils.fillResponseManagerWithResponses( wrappedRequest, false, _formResponseManager, _stepDisplayTree.getQuestions( ), false );

        }
        catch( QuestionValidationException exception )
        {
            return getStepView(  request );
        }

        if ( isUpload )
        {

            List<Question> listQuestionStep = _stepDisplayTree.getQuestions( );
            List<FormQuestionResponse> listFormQuestionResponse = _formResponseManager.findResponsesFor( _currentStep );
            String strIdEntry = strAttributeName.split( IEntryTypeService.PREFIX_ATTRIBUTE ) [1].trim( );

            if ( error != null )
            {

                for ( FormQuestionResponse formResponse : listFormQuestionResponse )
                {
                    if ( formResponse.getQuestion( ).getIdEntry( ) == Integer.parseInt( strIdEntry ) )
                    {

                        List<Response> listResponse = formResponse.getEntryResponse( );
                        Response response = new Response( );
                        response.setEntry( formResponse.getQuestion( ).getEntry( ) );
                        GenericAttributeError genAttError = new GenericAttributeError( );
                        genAttError.setErrorMessage( error );
                        listResponse.add( response );
                        formResponse.setError( genAttError );

                        formResponse.setEntryResponse( listResponse );
                        break;
                    }

                }
                _formResponseManager.addResponses( listFormQuestionResponse );
            }

            // if the entry type is Automatic file Reading, we fill the form responses question with ocr values readed
            else
            if ( EntryTypeAutomaticFileReading.fill( listQuestionStep, listFormQuestionResponse, wrappedRequest ) )
            {

                _formResponseManager.addResponses( listFormQuestionResponse );
            }
        }

        return getStepView(  request );
    }

    private void initFormResponseManager( HttpServletRequest request, Form form )
    {
        LuteceUser user = SecurityService.getInstance( ).getRegisteredUser( request );

        if ( _formResponseManager == null || !_formResponseManager.getIsResponseLoadedFromBackup() && !IsRequestComingFromAction)
        {
            if ( user != null  && form.isBackupEnabled() )
            {
                _formResponseManager = _formService.createFormResponseManagerFromBackUp( form, user.getName( ) );
                if( _formResponseManager.getCurrentStep( ) != null )
                {
                    _currentStep = _formResponseManager.getCurrentStep( );
                }
                else
                {
                    _currentStep = StepHome.getInitialStep( form.getId( ) );
                }
            }
            else
            {
                _formResponseManager = new FormResponseManager( form );
            }
            _captchaPassage.reset( );
            if ( _formResponseManager.getIsResponseLoadedFromBackup( ) && _currentStep != null && !_currentStep.isInitial( ) )
            {
                // a response saved by its signed-in user and taken up after the initial step: its initial step was submitted, with its captcha,
                // when it was filled in, and is not displayed again
                _captchaPassage.pass( CaptchaPassage.Place.INITIAL_STEP );
            }
        }
    }

    /**
     * save the response of form
     *
     * @param form
     *            the form
     * @param request
     *            The Http request request
     * @throws SiteMessageException
     *             the exception
     */
    private void saveFormResponse( Form form, HttpServletRequest request ) throws SiteMessageException
    {
        if ( _nIdFormInactiveStateBypassed == form.getId( ) )
        {
            // form was in testing mode; do not save response
            LOGGER.info( "The response of the form {} is not saved: the form is inactive and displayed for a test", form.getId( ) );
            return;
        }
        FormResponse formResponse = _formResponseManager.getFormResponse( );
        if ( form.isAuthentificationNeeded( ) )
        {
            LuteceUser user = SecurityService.getInstance( ).getRegisteredUser( request );
            formResponse.setGuid( user.getName( ) );
        }

        try
        {
            _formService.saveForm( form, formResponse );
        }
        catch( QuotaLockTimeoutException e )
        {
            // Too many simultaneous submissions: the quota is not necessarily reached, the user can try again
            SiteMessageService.setMessage( request, FormsConstants.MESSAGE_ERROR_QUOTA_BUSY, SiteMessage.TYPE_ERROR );
        }
        catch( MaxFormResponseException e)
        {
            SiteMessageService.setMessage( request, FormsConstants.MESSAGE_ERROR_NUMBER_MAX_RESPONSE_FORM, SiteMessage.TYPE_ERROR );
        }
        catch( FormResponseAlreadySubmittedException e )
        {
            // The draft has been submitted or reset from another window or device
            SiteMessageService.setMessage( request, FormsConstants.MESSAGE_ERROR_ALREADY_SUBMITTED, SiteMessage.TYPE_ERROR );
        }
        catch( AppException e )
        {
            // The response has been rolled back : tell the user rather than let them believe it was saved
            LOGGER.error( "Unable to save the response of the form {}. The response has been rolled back.", form.getId( ), e );
            SiteMessageService.setMessage( request, FormsConstants.MESSAGE_ERROR_SAVING_FORM_RESPONSE, SiteMessage.TYPE_ERROR );
        }

        _accessControlService.cleanSessionData( request, form.getId( ), Form.RESOURCE_TYPE );

        try
        {
            _formService.processFormAction( form, formResponse );
        }
        catch( RuntimeException e )
        {
            // the response is saved: the user gets the confirmation
            LOGGER.error( "The response {} of the form {} is saved but its workflow is not started: it has no state, its automatic actions and its acknowledgement are not done, they are to be done by hand",
                    formResponse.getId( ), form.getId( ), RepeatedErrorLog.withoutMessages( e ) );
        }
    }

    /**
     * initialize the object.
     */
    private void init( HttpServletRequest request )
    {
        _captchaPassage.reset( );
        _formResponseManager = null;
        _currentStep = null;
        _stepDisplayTree = null;
        _breadcrumb = null;
        _nIdFormInactiveStateBypassed = FormsConstants.INCORRECT_ID;
        IsRequestComingFromAction = false;
        _formsAsynchronousUploadHandler.removeSessionFiles( request.getSession( ) );
    }

    /**
     *  reinitialize the object after save.
     *
     * @param request
     *            the HTTP request
     */
    private void initAfterSave( HttpServletRequest request )
    {
        _captchaPassage.reset( );
        _formResponseManager = null;
        _currentStep = null;
        _stepDisplayTree = null;
        _breadcrumb = null;
        IsRequestComingFromAction = false;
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
        _captchaPassage.reset( );
        _currentStep = StepHome.getInitialStep( nIdForm );
        _formResponseManager = null;
        _stepDisplayTree = null;
        _breadcrumb = null;
        IsRequestComingFromAction = false;
    }

    /**
     * ckeck if the session has expired
     *
     *
     */
    private boolean isSessionLost( )
    {
        return ( _currentStep == null && _formResponseManager == null && _stepDisplayTree == null && _breadcrumb == null );
    }

    /**
     * Check if the form being processed is the one currently stored in the user's session
     * 
     * @param request
     *            The HttpServletRequest of the current user
     * @return true if the form corresponds to the current session, returns false otherwise
     */
    private boolean isFormSessionValid( HttpServletRequest request )
    {
        int nIdForm = NumberUtils.toInt( request.getParameter( FormsConstants.PARAMETER_ID_FORM ), FormsConstants.DEFAULT_ID_VALUE );

        if ( nIdForm != FormsConstants.DEFAULT_ID_VALUE && _currentStep != null )
        {
            return nIdForm == _currentStep.getIdForm( );
        }
        return false;
    }
}
