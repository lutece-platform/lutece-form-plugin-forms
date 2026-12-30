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

import java.util.Objects;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import jakarta.enterprise.context.SessionScoped;
import jakarta.enterprise.event.Event;
import jakarta.inject.Inject;
import jakarta.inject.Named;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import fr.paris.lutece.portal.service.admin.AccessDeniedException;
import fr.paris.lutece.plugins.forms.business.Form;
import fr.paris.lutece.plugins.forms.business.FormDisplay;
import fr.paris.lutece.plugins.forms.business.FormDisplayHome;
import org.apache.commons.collections.CollectionUtils;
import org.apache.commons.lang3.EnumUtils;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.math.NumberUtils;

import fr.paris.lutece.plugins.forms.business.ConditionControl;
import fr.paris.lutece.plugins.forms.business.Control;
import fr.paris.lutece.plugins.forms.business.ControlGroup;
import fr.paris.lutece.plugins.forms.business.ControlGroupHome;
import fr.paris.lutece.plugins.forms.business.ControlHome;
import fr.paris.lutece.plugins.forms.business.ControlType;
import fr.paris.lutece.plugins.forms.business.LogicalOperator;
import fr.paris.lutece.plugins.forms.business.Question;
import fr.paris.lutece.plugins.forms.business.QuestionHome;
import fr.paris.lutece.plugins.forms.business.Step;
import fr.paris.lutece.plugins.forms.business.StepHome;
import fr.paris.lutece.plugins.forms.business.Transition;
import fr.paris.lutece.plugins.forms.business.TransitionHome;
import fr.paris.lutece.plugins.forms.service.EntryServiceManager;
import fr.paris.lutece.plugins.forms.service.FormsResourceIdService;
import fr.paris.lutece.plugins.forms.service.event.ControlEvent;
import fr.paris.lutece.plugins.forms.util.FormsConstants;
import fr.paris.lutece.plugins.forms.validation.IValidator;
import fr.paris.lutece.plugins.genericattributes.business.EntryType;
import fr.paris.lutece.portal.service.event.EventAction;
import fr.paris.lutece.portal.service.event.Type.TypeQualifier;
import fr.paris.lutece.portal.service.i18n.I18nService;
import fr.paris.lutece.portal.service.message.AdminMessage;
import fr.paris.lutece.portal.service.message.AdminMessageService;
import fr.paris.lutece.portal.service.template.AppTemplateService;
import fr.paris.lutece.portal.service.util.AppPathService;
import fr.paris.lutece.portal.service.util.AppPropertiesService;
import fr.paris.lutece.portal.util.mvc.utils.MVCUtils;
import fr.paris.lutece.portal.util.mvc.admin.annotations.Controller;
import fr.paris.lutece.portal.web.cdi.mvc.Models;
import fr.paris.lutece.portal.util.mvc.commons.annotations.Action;
import fr.paris.lutece.portal.util.mvc.commons.annotations.View;
import fr.paris.lutece.portal.web.util.LocalizedPaginator;
import fr.paris.lutece.portal.service.template.HtmlMarkup;
import fr.paris.lutece.util.ReferenceItem;
import fr.paris.lutece.util.ReferenceList;
import fr.paris.lutece.util.html.AbstractPaginator;
import fr.paris.lutece.util.html.HtmlTemplate;
import fr.paris.lutece.util.url.UrlItem;

/**
 * This class provides the user interface to manage Form controls ( manage, create, modify, remove )
 */
@SessionScoped
@Named
@Controller( controllerJsp = "ManageControls.jsp", controllerPath = "jsp/admin/plugins/forms/", right = "FORMS_MANAGEMENT", securityTokenEnabled=true )
public class FormControlJspBean extends AbstractJspBean
{

    private static final long serialVersionUID = -9023450166890042022L;

    private static final String TEMPLATE_MANAGE_CONTROL = "/admin/plugins/forms/manage_control.html";
    private static final String TEMPLATE_MANAGE_CONDITION_CONTROL = "/admin/plugins/forms/manage_condition_control.html";
    private static final String TEMPLATE_MODIFY_TRANSITION_CONTROL = "/admin/plugins/forms/modify_transition_control.html";
    private static final String TEMPLATE_MODIFY_CONDITION_CONTROL = "/admin/plugins/forms/modify_condition_control.html";
    private static final String TEMPLATE_MODIFY_QUESTION_CONTROL = "/admin/plugins/forms/modify_question_control.html";

    // Properties for page titles
    private static final String PROPERTY_PAGE_TITLE_MODIFY_CONTROL = "forms.modify_control.pageTitle";
    private static final String PROPERTY_ITEM_PER_PAGE = "forms.itemsPerPage";

    // Validations
    private static final String CONTROL_VALIDATION_ATTRIBUTES_PREFIX = "forms.model.entity.control.attribute.";

    // Views
    private static final String VIEW_MANAGE_CONTROL = "manageControl";
    private static final String VIEW_MANAGE_CONDITION_CONTROL = "manageConditionControl";
    private static final String VIEW_MODIFY_CONTROL = "modifyControl";
    private static final String VIEW_MODIFY_CONDITION_CONTROL = "modifyConditionControl";
    private static final String VIEW_CONFIRM_REMOVE_CONTROL = "confirmRemoveControl";
    // view of FormQuestionJspBean (ManageQuestions.jsp), return of the removal of an orphan control
    private static final String VIEW_MANAGE_QUESTIONS = "manageQuestions";

    // Actions
    private static final String ACTION_MODIFY_CONTROL = "modifyControl";
    private static final String ACTION_REMOVE_CONTROL = "removeControl";
    private static final String ACTION_MODIFY_LOGICAL_OPERATOR = "modifyLogicalOperator";

    // Infos
    private static final String INFO_CONTROL_CREATED = "forms.info.control.created";
    private static final String INFO_CONTROL_UPDATED = "forms.info.control.updated";
    private static final String INFO_CONTROL_REMOVED = "forms.info.control.removed";
    private static final String MESSAGE_CONFIRM_REMOVE_CONTROL = "forms.message.confirmRemoveControl";
    private static final String INFO_CONDITION_TITLE = "forms.modify_condition_control.title";

    // Errors
    private static final String ERROR_CONTROL_REMOVED = "forms.error.deleteControl";
    private static final String ERROR_QUESTION_VALIDATOR_MATCH = "forms.error.control.validatorMatch";
    private static final String ERROR_VALIDATOR_VALUE_MATCH = "forms.error.control.valueMatch";

    // Markers
    private static final String MARK_LIST_CONTROL = "control_list";
    private static final String MARK_LIST_CONDITION_CONTROL = "condition_control_list";
    private static final String MARK_LOGICAL_OPERATORS_LIST = "logicalOperators";
    private static final String MARK_PAGINATOR = "paginator";
    private static final String MARK_NB_ITEMS_PER_PAGE = "nb_items_per_page";

    private static final String PARAMETER_PAGE_INDEX = "page_index";

    // Session variable to store working values
    private int _nIdTarget;
    private Question _question;
    private Control _control;
    private Step _step;
    private String _strControlTemplate;
    private String _strControlTitle;
    private ControlType _controlType;

    private final int _nDefaultItemsPerPage = AppPropertiesService.getPropertyInt( PROPERTY_ITEM_PER_PAGE, 50 );
    private String _strCurrentPageIndex;
    private int _nItemsPerPage;
    @Inject
    private Event<ControlEvent> _controlCreatedEvent;
    @Inject
    private Event<ControlEvent> _controlRemovedEvent;
    @Inject
    private EntryServiceManager _entryServiceManager;
    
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
    @View( value = VIEW_MANAGE_CONTROL, defaultView = true )
    public String getManageControl( HttpServletRequest request )
    {
        clearAttributes( );
        retrieveParameters( request );

        if ( _step == null || _controlType == null )
        {
            return redirectToViewManageForm( request );
        }

        List<Control> listControl = ControlHome.getControlByControlTargetAndType( _nIdTarget, _controlType );

        LocalizedPaginator<Control> paginator = new LocalizedPaginator<>( listControl, _nItemsPerPage, getJspManageForm( request ), PARAMETER_PAGE_INDEX,
                _strCurrentPageIndex, getLocale( ) );

        _strCurrentPageIndex = AbstractPaginator.getPageIndex( request, AbstractPaginator.PARAMETER_PAGE_INDEX, _strCurrentPageIndex );
        _nItemsPerPage = AbstractPaginator.getItemsPerPage( request, AbstractPaginator.PARAMETER_ITEMS_PER_PAGE, _nItemsPerPage, _nDefaultItemsPerPage );
        Models model = getRequestModel( );
        if(_controlType == ControlType.TRANSITION) {
            Transition transition = TransitionHome.findByPrimaryKey( _nIdTarget );
            model.put( "nextStepTitle", StepHome.findByPrimaryKey( transition.getNextStep() ).getTitle( ) );
        }
        model.put( MARK_PAGINATOR, paginator );
        model.put( MARK_NB_ITEMS_PER_PAGE, StringUtils.EMPTY + _nItemsPerPage );
        model.put( FormsConstants.PARAMETER_CONTROL_TYPE, _controlType.name( ) );
        model.put( FormsConstants.MARK_VALIDATOR_MANAGER, _entryServiceManager );
        model.put( FormsConstants.MARK_QUESTION, _question );
        model.put( FormsConstants.MARK_STEP, _step );
        model.put( MARK_LIST_CONTROL, listControl );
        Locale locale = getLocale( );
        HtmlTemplate templateList = getTemplateWithPageToken( TEMPLATE_MANAGE_CONTROL, locale, request );

        return getAdminPage( templateList.getHtml( ) );
    }

    /**
     * Set the retrieved parameters
     *
     * @param request
     *            The http request
     */
    private void retrieveParameters( HttpServletRequest request )
    {
        int nIdStep = NumberUtils.toInt( request.getParameter( FormsConstants.PARAMETER_ID_STEP ), FormsConstants.DEFAULT_ID_VALUE );
        _step = StepHome.findByPrimaryKey( nIdStep );

        String strControlType = request.getParameter( FormsConstants.PARAMETER_CONTROL_TYPE );
        _controlType = EnumUtils.getEnum( ControlType.class, strControlType );

        _nIdTarget = NumberUtils.toInt( request.getParameter( FormsConstants.PARAMETER_ID_TARGET ), FormsConstants.DEFAULT_ID_VALUE );
    }

    /**
     *
     * @param request
     *            The http request
     */
    private void initControl( HttpServletRequest request )
    {
        int nIdControl = NumberUtils.toInt( request.getParameter( FormsConstants.PARAMETER_ID_CONTROL ), FormsConstants.DEFAULT_ID_VALUE );

        _control = ControlHome.findByPrimaryKey( nIdControl );

        if ( _control == null )
        {
            _control = new Control( );
            _control.setControlType( _controlType.getLabel( ) );
            _control.setIdControlTarget( _nIdTarget );

            if ( ControlType.VALIDATION.equals( _controlType )
                    || ControlType.CONDITIONAL.equals( _controlType ) )
            {
                Set<Integer> listQuestion = new HashSet<>( );
                if ( ControlType.CONDITIONAL.equals( _controlType ) )
                {
                    FormDisplay formDisplay = FormDisplayHome.findByPrimaryKey( _nIdTarget );
                    listQuestion.add( formDisplay.getCompositeId( ) );
                    // the group of the conditions of the target, never a group named by the request (it could be the one of another form)
                    _control.setIdControlGroup( findControlGroupOfTarget( _nIdTarget ) );
                }
                else
                {
                    listQuestion.add( _nIdTarget );
                }
                _control.setListIdQuestion( listQuestion );
            }
        }
        else
        {
            _question = QuestionHome.findByPrimaryKey( _control.getListIdQuestion( ).iterator( ).next( ) );
            if ( _question != null )
            {
                _step = StepHome.findByPrimaryKey( _question.getIdStep( ) );
            }
        }

        if ( ControlType.TRANSITION.equals( _controlType ) )
        {
            _strControlTemplate = TEMPLATE_MODIFY_TRANSITION_CONTROL;
        }
        else
        if ( ControlType.VALIDATION.equals( _controlType ) )
        {
            _strControlTemplate = TEMPLATE_MODIFY_QUESTION_CONTROL;
        }
        else if ( ControlType.CONDITIONAL.equals( _controlType ) )
        {
            _strControlTemplate = TEMPLATE_MODIFY_CONDITION_CONTROL;
        }

    }

    /**
     * display the Manage Condition Control View
     *
     * @param request
     *            The HTTP request
     * @return The page
     */
    @View( value = VIEW_MANAGE_CONDITION_CONTROL, securityTokenAction = ACTION_MODIFY_LOGICAL_OPERATOR )
    public String getManageConditionControl( HttpServletRequest request )
    {
        clearAttributes( );
        retrieveParameters( request );

        if ( _step == null || _controlType == null )
        {
            return redirectToViewManageForm( request );
        }

        List<Control> listControl = ControlHome.getControlByControlTargetAndType( _nIdTarget, _controlType );
        List<ConditionControl> listConditionControl = new ArrayList<>();
        int nIdControlGroup = 0;
        for (Control control : listControl) {
            if (nIdControlGroup == 0) {
                nIdControlGroup = control.getIdControlGroup();
            }
            Question targetQuestion = QuestionHome.findByPrimaryKey( control.getListIdQuestion( ).iterator( ).next( ) );
            Step targetStep = StepHome.findByPrimaryKey( targetQuestion.getIdStep( ) );
            ConditionControl conditionControl = new ConditionControl(targetStep.getTitle(), targetQuestion.getTitle(), control);
            listConditionControl.add(conditionControl);
        }

        LocalizedPaginator<ConditionControl> paginator = new LocalizedPaginator<>( listConditionControl, _nItemsPerPage, getJspManageForm( request ), PARAMETER_PAGE_INDEX,
                _strCurrentPageIndex, getLocale( ) );

        _strCurrentPageIndex = AbstractPaginator.getPageIndex( request, AbstractPaginator.PARAMETER_PAGE_INDEX, _strCurrentPageIndex );
        _nItemsPerPage = AbstractPaginator.getItemsPerPage( request, AbstractPaginator.PARAMETER_ITEMS_PER_PAGE, _nItemsPerPage, _nDefaultItemsPerPage );

        Models model = getRequestModel( );
        model.put( MARK_PAGINATOR, paginator );
        model.put( MARK_NB_ITEMS_PER_PAGE, StringUtils.EMPTY + _nItemsPerPage );

        model.put( FormsConstants.PARAMETER_CONTROL_TYPE, _controlType.name( ) );
        model.put( FormsConstants.PARAMETER_ID_TARGET, _nIdTarget );
        model.put( FormsConstants.MARK_STEP_HOME, StepHome.class );
        model.put( FormsConstants.MARK_QUESTION_HOME, QuestionHome.class );
        model.put( FormsConstants.MARK_VALIDATOR_MANAGER, _entryServiceManager );
        model.put( FormsConstants.MARK_QUESTION, _question );
        model.put( FormsConstants.MARK_STEP, _step );

        model.put( MARK_LOGICAL_OPERATORS_LIST, ControlGroupHome.getLogicalOperatorsReferenceList(request.getLocale()) );
        ControlGroup controlGroup = ControlGroupHome.findByPrimaryKey(nIdControlGroup).orElse(null);
        model.put( FormsConstants.MARK_ID_CONTROL_GROUP, (controlGroup != null ? controlGroup.getId() : null) );
        model.put( FormsConstants.MARK_LOGICAL_OPERATOR_LABEL, (controlGroup != null ? controlGroup.getLogicalOperator().getLabel() : LogicalOperator.AND.getLabel()) );
        model.put( MARK_LIST_CONDITION_CONTROL, listConditionControl );

        Locale locale = getLocale( );
        HtmlTemplate templateList = getTemplateWithPageToken( TEMPLATE_MANAGE_CONDITION_CONTROL, locale, request );

        return getAdminPage( templateList.getHtml( ) );
    }

    /**
     * Change the logical operator (and / or) of the conditions of a target
     *
     * @param request
     *            The HTTP request
     * @return The URL of the condition list
     */
    @Action( ACTION_MODIFY_LOGICAL_OPERATOR )
    public String doModifyLogicalOperator( HttpServletRequest request )
    {
        clearAttributes( );
        retrieveParameters( request );

        if ( _step == null || _controlType == null )
        {
            return redirectToViewManageForm( request );
        }

        LogicalOperator logicalOperator = null;
        String strLogicalOperator = request.getParameter( FormsConstants.PARAMETER_LOGICAL_OPERATOR );
        for ( LogicalOperator operator : LogicalOperator.values( ) )
        {
            if ( operator.name( ).equalsIgnoreCase( strLogicalOperator ) )
            {
                logicalOperator = operator;
            }
        }

        List<Control> listControl = ControlHome.getControlByControlTargetAndType( _nIdTarget, _controlType );
        if ( logicalOperator != null && !listControl.isEmpty( ) )
        {
            List<ConditionControl> listConditionControl = new ArrayList<>( );
            int nIdControlGroup = listControl.get( 0 ).getIdControlGroup( );
            for ( Control control : listControl )
            {
                listConditionControl.add( new ConditionControl( null, null, control ) );
            }
            updateControlGroup( listConditionControl, ControlGroupHome.findByPrimaryKey( nIdControlGroup ).orElse( null ), logicalOperator );
        }

        Map<String, String> mapParameters = new HashMap<>( );
        mapParameters.put( FormsConstants.PARAMETER_ID_STEP, String.valueOf( _step.getId( ) ) );
        mapParameters.put( FormsConstants.PARAMETER_ID_TARGET, String.valueOf( _nIdTarget ) );
        mapParameters.put( FormsConstants.PARAMETER_CONTROL_TYPE, _controlType.name( ) );

        return redirect( request, VIEW_MANAGE_CONDITION_CONTROL, mapParameters );
    }

    /**
     * Gives the group of the conditions of a display: the one of its existing conditions
     *
     * @param nIdTarget
     *            the id of the display
     * @return the id of the group, or 0 if the display has no condition with a group yet
     */
    static int findControlGroupOfTarget( int nIdTarget )
    {
        return ControlHome.getControlByControlTargetAndType( nIdTarget, ControlType.CONDITIONAL ).stream( ).mapToInt( Control::getIdControlGroup )
                .filter( nId -> nId > 0 ).findFirst( ).orElse( 0 );
    }

    private void updateControlGroup(List<ConditionControl> listConditionControl, ControlGroup controlGroup, LogicalOperator logicalOperator)
    {
        if (logicalOperator != null) {
            if (controlGroup != null) {
                controlGroup.setLogicalOperator(logicalOperator);
                controlGroup = ControlGroupHome.update(controlGroup);
            } else {
                controlGroup = new ControlGroup();
                controlGroup.setLogicalOperator(logicalOperator);
                controlGroup = ControlGroupHome.create(controlGroup);
            }

            for (ConditionControl conditionalControl : listConditionControl) {
                Control control = conditionalControl.getControl();
                control.setIdControlGroup(controlGroup.getId());
                control = ControlHome.update(control);
                conditionalControl.setControl(control);
            }

        }
    }

    /**
     * Check that the user may modify the forms of the step and of the control kept in the session: the request may not name them
     *
     * @param request
     *            the request
     * @throws AccessDeniedException
     *             if the user is not allowed to modify one of the forms
     */
    private void checkUserPermissionOnCurrentControl( HttpServletRequest request ) throws AccessDeniedException
    {
        Set<Integer> setIdForm = ( _control != null ) ? ReferencedFormsResolver.getFormIds( _control ) : new HashSet<>( );
        if ( _step != null )
        {
            setIdForm.add( _step.getIdForm( ) );
        }
        for ( int nIdForm : setIdForm )
        {
            checkUserPermission( Form.RESOURCE_TYPE, String.valueOf( nIdForm ), FormsResourceIdService.PERMISSION_MODIFY, request, null );
            checkWorkgroupPermission( nIdForm, request );
        }
    }

    @View( value = VIEW_MODIFY_CONDITION_CONTROL, securityTokenAction = ACTION_MODIFY_CONTROL )
    public String getModifyConditionControl( HttpServletRequest request ) throws AccessDeniedException
    {
        // Entering the creation from the condition list: never reuse a target, step or control left in session by another form
        if ( request.getParameter( FormsConstants.PARAMETER_ID_TARGET ) != null )
        {
            clearAttributes( );
            retrieveParameters( request );
        }

        if ( _step == null )
        {
            int nIdStep = NumberUtils.toInt( request.getParameter( FormsConstants.PARAMETER_ID_STEP ), FormsConstants.DEFAULT_ID_VALUE );
            _step = StepHome.findByPrimaryKey( nIdStep );
        }

        checkUserPermissionOnCurrentControl( request );

        if ( _control == null )
        {
            initControl( request );
        }

        if ( _control == null && !retrieveControlFromRequest( request ) )
        {
            return redirectToViewManageForm( request );
        }

        Models model = getRequestModel( );
        _strControlTitle = I18nService.getLocalizedString( INFO_CONDITION_TITLE, request.getLocale( ) );

        if ( _control != null )
        {
            buildControlModel( request, model );
        }
        else
        {
            redirectToViewManageForm( request );
        }

        _strControlTemplate = TEMPLATE_MODIFY_CONDITION_CONTROL;
        return getPage( INFO_CONDITION_TITLE, _strControlTemplate );
    }

    /**
     * Returns the form to modify a control
     *
     * @param request
     *            The Http request
     * @return the html code of the control form
     * @throws AccessDeniedException
     *             if the user is not allowed to modify the form of the control
     */
    @View( VIEW_MODIFY_CONTROL )
    public String getModifyControl( HttpServletRequest request ) throws AccessDeniedException
    {
        // A control named by the request and not the one of the session (a bookmark, another tab): its context is read from the control
        int nIdControl = NumberUtils.toInt( request.getParameter( FormsConstants.PARAMETER_ID_CONTROL ), FormsConstants.DEFAULT_ID_VALUE );
        if ( nIdControl != FormsConstants.DEFAULT_ID_VALUE && ( _control == null || _control.getId( ) != nIdControl ) )
        {
            Control control = ControlHome.findByPrimaryKey( nIdControl );
            if ( control == null || !restoreContextFromControl( control ) )
            {
                return redirectToViewManageForm( request );
            }
        }

        // No control in the request and no list of controls opened before: nothing tells what the control applies to
        if ( _controlType == null )
        {
            return redirectToViewManageForm( request );
        }

        if ( _step == null )
        {
            int nIdStep = NumberUtils.toInt( request.getParameter( FormsConstants.PARAMETER_ID_STEP ) );
            _step = StepHome.findByPrimaryKey( nIdStep );
        }

        checkUserPermissionOnCurrentControl( request );

        if ( _controlType != ControlType.CONDITIONAL && _control == null )
        {
            initControl( request );
        }

        if ( _control == null && !retrieveControlFromRequest( request ) )
        {
            return redirectToViewManageForm( request );
        }

        Models model = getRequestModel( );

        if ( _control != null )
        {
            buildControlModel( request, model );
        }
        else
        {
            redirectToViewManageForm( request );
        }

        return getPage( PROPERTY_PAGE_TITLE_MODIFY_CONTROL, _strControlTemplate );
    }

    /**
     * Build the model for Create and Modify Control views
     *
     * @param request
     *            the Http request
     * @param model
     *            the Model
     */
    private void buildControlModel( HttpServletRequest request, Models model )
    {
        String strValidatorName = request.getParameter( FormsConstants.PARAMETER_VALIDATOR_NAME );

        String valSubmit;
        if ( _controlType == ControlType.CONDITIONAL) {
            valSubmit = request.getParameter( FormsConstants.PARAMETER_VIEW_MODIFY_CONDITION_CONTROL );
        } else {
            valSubmit = request.getParameter( FormsConstants.PARAMETER_VIEW_MODIFY_CONTROL );
        }

        if ( _controlType == ControlType.CONDITIONAL && valSubmit != null && valSubmit.equals( FormsConstants.VALIDATE_STEP ) ) {
            int nIdStep = NumberUtils.toInt( request.getParameter( FormsConstants.PARAMETER_ID_STEP ) );
            _step = StepHome.findByPrimaryKey( nIdStep );
        }

        if(_step == null)
        {
            int nIdStep = NumberUtils.toInt( request.getParameter( FormsConstants.PARAMETER_ID_STEP ) );
            _step = StepHome.findByPrimaryKey( nIdStep );
        }

        boolean bStepChanged = false;
        if ( valSubmit != null && valSubmit.equals( FormsConstants.VALIDATE_STEP ) )
        {
            bStepChanged = true;
        }

        ReferenceList referenceListQuestion = new ReferenceList( );
        for ( Question question : QuestionHome.getQuestionsListByStep( _step.getId() ) )
        {

            referenceListQuestion.addItem( question.getId( ), question.getTitle( ) );
        }

        if ( StringUtils.isNotEmpty( strValidatorName ) && !strValidatorName.equals( _control.getValidatorName( ) ) )
        {
            _control.setValidatorName( strValidatorName );
            _control.setValue( StringUtils.EMPTY );
        }

        int nIdQuestion;

        if ( bStepChanged )
        {
            _control.setListIdQuestion( null );
            _control.setValidatorName( StringUtils.EMPTY );
            _control.setValue( StringUtils.EMPTY );
            nIdQuestion = referenceListQuestion.isEmpty( ) ? FormsConstants.DEFAULT_ID_VALUE : NumberUtils.toInt( referenceListQuestion.get( 0 ).getCode( ) );
        } else if ( valSubmit != null && valSubmit.equals( FormsConstants.VALIDATE_QUESTION ) ) {
            nIdQuestion = NumberUtils.toInt( request.getParameter( FormsConstants.PARAMETER_ID_QUESTION ), FormsConstants.DEFAULT_ID_VALUE );
        }
        else
        {
            if( _control.getListIdQuestion( ) != null && !_control.getListIdQuestion( ).isEmpty( ) )
            {
                nIdQuestion = _control.getListIdQuestion( ).iterator( ).next( );
            }
            else
            {
                nIdQuestion = FormsConstants.DEFAULT_ID_VALUE;
            }
        }

        if ( nIdQuestion != FormsConstants.DEFAULT_ID_VALUE
                && ( _control.getListIdQuestion( ) == null || _control.getListIdQuestion( ).stream( ).noneMatch( p -> p.equals( nIdQuestion ) ) ) )
        {

            Set<Integer> listIdQuestion = new HashSet<>( );
            listIdQuestion.add( nIdQuestion );
            _control.setListIdQuestion( listIdQuestion );

            _control.setValidatorName( StringUtils.EMPTY );
            _control.setValue( StringUtils.EMPTY );
        }

        if ( _control.getListIdQuestion( ) != null && !_control.getListIdQuestion( ).isEmpty( ) )
        {
            Question q = QuestionHome.findByPrimaryKey( _control.getListIdQuestion( ).iterator( ).next( ) );
            EntryType ent = q.getEntry( ).getEntryType( );

            ReferenceList refListAvailableValidator = _entryServiceManager.getRefListAvailableValidator( ent );
            for ( int idQuest : _control.getListIdQuestion( ) )
            {
                Question question = QuestionHome.findByPrimaryKey( idQuest );
                if ( question != null && question.getEntry( ) != null )
                {
                    EntryType entryType = question.getEntry( ).getEntryType( );
                    ReferenceList refListAvailableValidatorTemp = _entryServiceManager.getRefListAvailableValidator( entryType );
                    ReferenceList refListAvailTemp = new ReferenceList( );
                    for ( ReferenceItem refList : refListAvailableValidatorTemp )
                    {
                        if ( refListAvailableValidator.stream( ).anyMatch( p -> p.getCode( ).equals( refList.getCode( ) ) ) )
                        {
                            refListAvailTemp.add( refList );
                        }
                    }
                    refListAvailableValidator = refListAvailTemp;
                }
            }
            model.put( FormsConstants.MARK_AVAILABLE_VALIDATORS, refListAvailableValidator );

            if ( CollectionUtils.isNotEmpty( refListAvailableValidator ) && StringUtils.isEmpty( _control.getValidatorName( ) ) )
            {
                _control.setValidatorName( refListAvailableValidator.get( 0 ).getCode( ) );
            }

        }

        String strValidatorTemplate = StringUtils.EMPTY;

        if ( StringUtils.isNotEmpty( _control.getValidatorName( ) ) )
        {
            IValidator validator = _entryServiceManager.getValidator( _control.getValidatorName( ) );
            strValidatorTemplate = validator.getDisplayHtml( _control );
        }
        if(_controlType.name() == "TRANSITION") {
            model.put("nextStepTitle", request.getParameter("nextStepTitle"));
        }

        model.put( FormsConstants.MARK_QUESTION, _question );
        model.put( FormsConstants.MARK_STEP, _step );
        model.put( FormsConstants.MARK_CONTROL_TEMPLATE, HtmlMarkup.of( strValidatorTemplate ) );
        model.put( FormsConstants.MARK_CONTROL, _control );
        model.put( FormsConstants.MARK_ID_STEP, _nIdTarget );
        model.put( FormsConstants.MARK_TARGET_ID_STEP, _step.getId() );
        model.put( FormsConstants.MARK_TARGET_ID_QUESTION, nIdQuestion );
        model.put( FormsConstants.MARK_QUESTION_LIST, referenceListQuestion );
        model.put( FormsConstants.MARK_AVAILABLE_STEPS, StepHome.getStepReferenceListByForm( _step.getIdForm( ) ) );
        model.put( FormsConstants.MARK_CONDITION_TITLE, _strControlTitle );
    }

    /**
     * Process the data modification of a control
     *
     * @param request
     *            The Http Request
     * @return The Jsp URL of the process result
     * @throws AccessDeniedException
     *             if the user is not allowed to modify the form of the control
     */
    @Action( ACTION_MODIFY_CONTROL )
    public String doModifyControl( HttpServletRequest request ) throws AccessDeniedException
    {
        checkUserPermissionOnCurrentControl( request );

        if ( !populateAndValidateControl( request ) )
        {
            return redirectView( request, VIEW_MODIFY_CONTROL );
        }

        if ( _control.getId( ) > 0 )
        {
            ControlHome.update( _control );
            ControlEvent controlEvent = new ControlEvent( _control, request );
            _controlRemovedEvent.select( ControlEvent.class, new TypeQualifier( EventAction.REMOVE ) ).fire( controlEvent );
            _controlCreatedEvent.select( ControlEvent.class, new TypeQualifier( EventAction.CREATE ) ).fire( controlEvent );

            request.setAttribute( FormsConstants.PARAMETER_INFO_KEY, INFO_CONTROL_UPDATED );
        }
        else
        {
            ControlHome.create( _control );
            ControlEvent controlEvent = new ControlEvent( _control, request );
            _controlCreatedEvent.select( ControlEvent.class, new TypeQualifier( EventAction.CREATE ) ).fire( controlEvent );

            request.setAttribute( FormsConstants.PARAMETER_INFO_KEY, INFO_CONTROL_CREATED );
        }

        return redirect( request, getControlReturnUrl( request ) );
    }

    /**
     * Manages the removal form of a Control whose identifier is in the http request
     *
     * @param request
     *            The Http request
     * @return the html code to confirm
     */
    @View( value = VIEW_CONFIRM_REMOVE_CONTROL, securityTokenAction = ACTION_REMOVE_CONTROL )
    public String getConfirmRemoveControl( HttpServletRequest request )
    {
        int nIdControlToRemove = NumberUtils.toInt( request.getParameter( FormsConstants.PARAMETER_ID_CONTROL ), FormsConstants.DEFAULT_ID_VALUE );

        UrlItem url = new UrlItem( getActionUrl( ACTION_REMOVE_CONTROL ) );
        url.addParameter( FormsConstants.PARAMETER_ID_CONTROL, nIdControlToRemove );

        String strMessageUrl = AdminMessageService.getMessageUrl( request, MESSAGE_CONFIRM_REMOVE_CONTROL, url.getUrl( ), AdminMessage.TYPE_CONFIRMATION );

        return redirect( request, strMessageUrl );

    }

    /**
     * Handles the removal of a Transition
     *
     * @param request
     *            The Http request
     * @return the jsp URL to display the form to manage Transition
     */
    @Action( ACTION_REMOVE_CONTROL )
    public String doRemoveControl( HttpServletRequest request )
    {
        if ( !retrieveControlFromRequest( request ) )
        {
            return redirectToViewManageForm( request );
        }

        int nIdControlToRemove = NumberUtils.toInt( request.getParameter( FormsConstants.PARAMETER_ID_CONTROL ), FormsConstants.DEFAULT_ID_VALUE );

        Control controlToRemove = ControlHome.findByPrimaryKey( nIdControlToRemove );

        // The context of the return is the one of the removed control, whatever the session holds
        if ( controlToRemove != null && restoreContextFromControl( controlToRemove ) )
        {
            ControlHome.remove( _control.getId( ) );
            if (ControlType.CONDITIONAL.getLabel().equals(_control.getControlType())
                    && ControlHome.getControlCountByControlTargetAndType(_control.getIdControlTarget(), ControlType.CONDITIONAL) == 0) {
                ControlGroupHome.remove(_control.getIdControlGroup());
            }
            
            ControlEvent controlEvent = new ControlEvent( _control, request );
            _controlRemovedEvent.select( ControlEvent.class, new TypeQualifier( EventAction.REMOVE ) ).fire( controlEvent );
            
            request.setAttribute( FormsConstants.PARAMETER_INFO_KEY, INFO_CONTROL_REMOVED );
        }
        else
        {
            // A control whose target (transition, display) no longer exists: removed as well, back to the questions it reads
            String strOrphanReturnUrl = ( controlToRemove != null ) ? removeOrphanControl( request, controlToRemove ) : null;
            if ( strOrphanReturnUrl != null )
            {
                return redirect( request, strOrphanReturnUrl );
            }
            addError( ERROR_CONTROL_REMOVED, getLocale( ) );
            return redirectToViewManageForm( request );
        }

        return redirect( request, getControlReturnUrl( request ) );
    }

    /**
     * Removes a control whose target no longer exists (LUT-35553 refused it, leaving the removal to SQL). The form of the control is the one of the
     * questions it reads: processController checked the rights and the workgroup of the user on that form (ReferencedFormsResolver); a control that
     * reads no existing question is not removed, nothing telling which form it belongs to.
     *
     * @param request
     *            the request
     * @param control
     *            the control to remove
     * @return the URL of the questions of the step of the first question the control reads, or null if the control was not removed
     */
    private String removeOrphanControl( HttpServletRequest request, Control control )
    {
        Step step = null;
        if ( control.getListIdQuestion( ) != null )
        {
            step = control.getListIdQuestion( ).stream( ).sorted( ).map( QuestionHome::findByPrimaryKey ).filter( Objects::nonNull )
                    .map( question -> StepHome.findByPrimaryKey( question.getIdStep( ) ) ).filter( Objects::nonNull ).findFirst( ).orElse( null );
        }
        if ( step == null )
        {
            return null;
        }

        ControlHome.remove( control.getId( ) );
        if ( ControlType.CONDITIONAL.getLabel( ).equals( control.getControlType( ) )
                && ControlHome.getControlCountByControlTargetAndType( control.getIdControlTarget( ), ControlType.CONDITIONAL ) == 0 )
        {
            ControlGroupHome.remove( control.getIdControlGroup( ) );
        }
        _controlRemovedEvent.select( ControlEvent.class, new TypeQualifier( EventAction.REMOVE ) ).fire( new ControlEvent( control, request ) );
        clearAttributes( );

        UrlItem url = new UrlItem( AppPathService.getBaseUrl( request ) + FormsConstants.JSP_MANAGE_QUESTIONS );
        url.addParameter( MVCUtils.PARAMETER_VIEW, VIEW_MANAGE_QUESTIONS );
        url.addParameter( FormsConstants.PARAMETER_ID_STEP, step.getId( ) );
        url.addParameter( FormsConstants.PARAMETER_INFO_KEY, INFO_CONTROL_REMOVED );
        return url.getUrl( );
    }

    /**
     * Retrieve the control object from request parameter
     *
     * @param request
     *            The request
     *
     * @return false if an error occurred, true otherwise
     */
    private boolean retrieveControlFromRequest( HttpServletRequest request )
    {
        boolean bSuccess = true;
        int nIdControl = NumberUtils.toInt( request.getParameter( FormsConstants.PARAMETER_ID_CONTROL ), FormsConstants.DEFAULT_ID_VALUE );

        if ( nIdControl == FormsConstants.DEFAULT_ID_VALUE )
        {
            bSuccess = false;
        }

        if ( _control == null || _control.getId( ) != nIdControl )
        {
            _control = ControlHome.findByPrimaryKey( nIdControl );
        }
        return bSuccess;
    }

    /**
     * Validate the Control field values
     *
     * @param request
     *            the Http request
     * @return True if the control is valid
     */
    private boolean populateAndValidateControl( HttpServletRequest request )
    {
        if ( CollectionUtils.isNotEmpty( _control.getListIdQuestion( ) ) && StringUtils.isNotEmpty( _control.getValidatorName( ) ) )
        {
            Set<Integer> listIdQuestion = ( _control.getListIdQuestion( ) != null ) ? _control.getListIdQuestion( ) : new HashSet<>( );
            for ( int nIdQuest : listIdQuestion )
            {
                Question question = QuestionHome.findByPrimaryKey( nIdQuest );
                if ( question.getEntry( ) != null )
                {
                    List<IValidator> listValidator = _entryServiceManager.getListAvailableValidator( question.getEntry( ).getEntryType( ) );
                    IValidator controlValidator = _entryServiceManager.getValidator( _control.getValidatorName( ) );

                    if ( !listValidator.contains( controlValidator ) )
                    {
                        _control.setValidatorName( StringUtils.EMPTY );
                        _control.setValue( StringUtils.EMPTY );
                        addError( ERROR_QUESTION_VALIDATOR_MATCH, getLocale( ) );
                        return false;
                    }
                }
            }
        }

        String strValidatorName = request.getParameter( FormsConstants.PARAMETER_VALIDATOR_NAME );

        if ( StringUtils.isNotEmpty( _control.getValidatorName( ) ) && !_control.getValidatorName( ).equals( strValidatorName ) )
        {
            addError( ERROR_VALIDATOR_VALUE_MATCH, getLocale( ) );
            _control.setValidatorName( strValidatorName );
            _control.setValue( StringUtils.EMPTY );
            return false;
        }

        // The posted data set the value of the control, not what it applies to: that was set by the views, whose forms have been checked
        int nIdControl = _control.getId( );
        String strControlType = _control.getControlType( );
        int nIdControlTarget = _control.getIdControlTarget( );
        int nIdControlGroup = _control.getIdControlGroup( );
        Set<Integer> listIdQuestion = _control.getListIdQuestion( );
        populate( _control, request, getLocale( ) );
        _control.setId( nIdControl );
        _control.setControlType( strControlType );
        _control.setIdControlTarget( nIdControlTarget );
        _control.setIdControlGroup( nIdControlGroup );
        _control.setListIdQuestion( listIdQuestion );

        IValidator validator = StringUtils.isEmpty( _control.getValidatorName( ) ) ? null : _entryServiceManager.getValidator( _control.getValidatorName( ) );

        if ( validator != null && !validator.isValidControlValue( _control.getValue( ) ) )
        {
            // saved, it would refuse all the answers of the users
            addError( ERROR_VALIDATOR_VALUE_MATCH, getLocale( ) );
            _control.setValue( StringUtils.EMPTY );
            return false;
        }

        return validateBean( _control, CONTROL_VALIDATION_ATTRIBUTES_PREFIX );
    }

    /**
     * Set the attributes of the bean from a stored control: its type, its target, its step and its template
     *
     * @param control
     *            the stored control
     * @return false if the control does not lead to a step of a form any more
     */
    private boolean restoreContextFromControl( Control control )
    {
        ControlType controlType = Arrays.stream( ControlType.values( ) ).filter( type -> type.getLabel( ).equals( control.getControlType( ) ) ).findFirst( )
                .orElse( null );
        if ( controlType == null )
        {
            return false;
        }

        Step step = null;
        Question question = null;
        switch( controlType )
        {
            case TRANSITION:
                Transition transition = TransitionHome.findByPrimaryKey( control.getIdControlTarget( ) );
                step = ( transition != null ) ? StepHome.findByPrimaryKey( transition.getFromStep( ) ) : null;
                break;
            case CONDITIONAL:
                FormDisplay formDisplay = FormDisplayHome.findByPrimaryKey( control.getIdControlTarget( ) );
                question = ( formDisplay != null ) ? QuestionHome.findByPrimaryKey( formDisplay.getCompositeId( ) ) : null;
                step = ( question != null ) ? StepHome.findByPrimaryKey( question.getIdStep( ) ) : null;
                break;
            default:
                question = QuestionHome.findByPrimaryKey( control.getIdControlTarget( ) );
                step = ( question != null ) ? StepHome.findByPrimaryKey( question.getIdStep( ) ) : null;
                break;
        }
        if ( step == null )
        {
            return false;
        }

        clearAttributes( );
        _control = control;
        _controlType = controlType;
        _nIdTarget = control.getIdControlTarget( );
        _step = step;
        _question = question;
        switch( controlType )
        {
            case TRANSITION:
                _strControlTemplate = TEMPLATE_MODIFY_TRANSITION_CONTROL;
                break;
            case CONDITIONAL:
                _strControlTemplate = TEMPLATE_MODIFY_CONDITION_CONTROL;
                break;
            default:
                _strControlTemplate = TEMPLATE_MODIFY_QUESTION_CONTROL;
                break;
        }
        return true;
    }

    /**
     * Clear all the attributes
     */
    private void clearAttributes( )
    {
        _strControlTemplate = null;
        _step = null;
        _control = null;
        _nIdTarget = 0;
        _question = null;
        _strControlTitle = null;
        _controlType = null;
    }

    /**
     *
     * @param request
     *            The Http request
     * @return the return URL string
     */
    private String getControlReturnUrl( HttpServletRequest request )
    {
        String strTargetJsp = StringUtils.EMPTY;
        int nIdStep = 0;

        switch( _controlType )
        {
            case CONDITIONAL:
                strTargetJsp = FormsConstants.JSP_MANAGE_QUESTIONS;
                FormDisplay formDisplay = FormDisplayHome.findByPrimaryKey( _control.getIdControlTarget( ) );
                Question question = QuestionHome.findByPrimaryKey( formDisplay.getCompositeId( ) );
                _step = StepHome.findByPrimaryKey( question.getIdStep( ) );
                nIdStep = _step.getId( );
                break;
            case TRANSITION:
                strTargetJsp = FormsConstants.JSP_MANAGE_TRANSITIONS;
                Transition transition = TransitionHome.findByPrimaryKey( _control.getIdControlTarget( ) );
                nIdStep = transition.getFromStep( );
                break;
            case VALIDATION:
                strTargetJsp = FormsConstants.JSP_MANAGE_QUESTIONS;
                nIdStep = _step.getId( );
                break;
            default:
                break;
        }

        UrlItem url = new UrlItem( AppPathService.getBaseUrl( request ) + strTargetJsp );
        url.addParameter( FormsConstants.PARAMETER_ID_STEP, nIdStep );

        if ( _nIdTarget > 0 )
        {
            url.addParameter( FormsConstants.PARAMETER_CONTROL_TYPE, _controlType.name( ) );
            url.addParameter( FormsConstants.PARAMETER_ID_TARGET, _nIdTarget );
        }

        String strInfoKey = (String) request.getAttribute( FormsConstants.PARAMETER_INFO_KEY );
        if ( StringUtils.isNotEmpty( strInfoKey ) )
        {
            url.addParameter( FormsConstants.PARAMETER_INFO_KEY, strInfoKey );
        }

        clearAttributes( );

        return url.getUrl( );
    }
}
