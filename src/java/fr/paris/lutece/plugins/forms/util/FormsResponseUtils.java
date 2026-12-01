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
package fr.paris.lutece.plugins.forms.util;

import java.sql.Date;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.stream.Collectors;

import javax.servlet.http.HttpServletRequest;

import fr.paris.lutece.portal.service.i18n.I18nService;
import fr.paris.lutece.portal.service.util.AppLogService;
import org.apache.commons.collections.CollectionUtils;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.math.NumberUtils;

import fr.paris.lutece.plugins.forms.business.Control;
import fr.paris.lutece.plugins.forms.business.ControlGroup;
import fr.paris.lutece.plugins.forms.business.ControlGroupHome;
import fr.paris.lutece.plugins.forms.business.ControlHome;
import fr.paris.lutece.plugins.forms.business.ControlType;
import fr.paris.lutece.plugins.forms.business.Form;
import fr.paris.lutece.plugins.forms.business.FormDisplay;
import fr.paris.lutece.plugins.forms.business.FormDisplayHome;
import fr.paris.lutece.plugins.forms.business.FormHome;
import fr.paris.lutece.plugins.forms.business.FormQuestionResponse;
import fr.paris.lutece.plugins.forms.business.FormResponse;
import fr.paris.lutece.plugins.forms.business.FormResponseHome;
import fr.paris.lutece.plugins.forms.business.LogicalOperator;
import fr.paris.lutece.plugins.forms.business.Question;
import fr.paris.lutece.plugins.forms.business.QuestionHome;
import fr.paris.lutece.plugins.forms.business.Step;
import fr.paris.lutece.plugins.forms.business.StepHome;
import fr.paris.lutece.plugins.forms.business.Transition;
import fr.paris.lutece.plugins.forms.business.TransitionHome;
import fr.paris.lutece.plugins.forms.exception.QuestionValidationException;
import fr.paris.lutece.plugins.forms.service.EntryServiceManager;
import fr.paris.lutece.plugins.forms.validation.IValidator;
import fr.paris.lutece.plugins.forms.web.FormResponseData;
import fr.paris.lutece.plugins.forms.web.FormResponseManager;
import fr.paris.lutece.plugins.forms.web.FormResponseXPage;
import fr.paris.lutece.plugins.forms.web.StepDisplayTree;
import fr.paris.lutece.plugins.forms.web.entrytype.DisplayType;
import fr.paris.lutece.plugins.forms.web.entrytype.IEntryDataService;
import fr.paris.lutece.plugins.genericattributes.business.GenericAttributeError;
import fr.paris.lutece.plugins.genericattributes.business.Response;
import fr.paris.lutece.plugins.genericattributes.service.entrytype.EntryTypeServiceManager;
import fr.paris.lutece.plugins.workflowcore.business.state.State;
import fr.paris.lutece.plugins.workflowcore.service.state.IStateService;
import fr.paris.lutece.plugins.workflowcore.service.state.StateService;
import fr.paris.lutece.portal.business.file.File;
import fr.paris.lutece.portal.business.file.FileHome;
import fr.paris.lutece.portal.business.physicalfile.PhysicalFileHome;
import fr.paris.lutece.portal.service.admin.AdminUserService;
import fr.paris.lutece.portal.service.message.SiteMessageException;
import fr.paris.lutece.portal.service.security.LuteceUser;
import fr.paris.lutece.portal.service.security.SecurityService;
import fr.paris.lutece.portal.service.spring.SpringContextService;
import fr.paris.lutece.portal.service.util.AppPathService;
import fr.paris.lutece.portal.service.util.AppPropertiesService;
import fr.paris.lutece.portal.util.mvc.utils.MVCUtils;
import fr.paris.lutece.portal.web.l10n.LocaleService;
import fr.paris.lutece.util.url.UrlItem;

public class FormsResponseUtils 
{
    private static ConcurrentMap<Integer, Object> _lockFormId = new ConcurrentHashMap<>( );
    // the lock taken around this map is the one of a form : two requests on two different forms hold two different locks and reach it at the same time,
    // so the map has to carry its own safety. The lock remains needed for the check then increment, which spans two methods.
    private static ConcurrentMap<Integer, Integer> _responsePerFormMap = new ConcurrentHashMap<>( );

	private FormsResponseUtils( )
	{
		
	}
	
	 /**
     * Check that a given user is allowed to access for manage the formResponse
     * 
     * @param formResponse
     *           the formsResponse
     * @param user
     *            the user trying to access the resource
     * @return true if the user can access for manage the given resource, false otherwise
     */
    public static boolean isAuthorized( FormResponse formResponse, LuteceUser user )
    {
        Form form= FormHome.findByPrimaryKey( formResponse.getFormId( ));
        return isAuthorized(  formResponse,  user, form );
    }
    /**
     * Check that a given user is allowed to access for manage the formResponse
     * 
     * @param formResponse
     *           the formsResponse
     * @param user
     *            the user trying to access the resource
     * @param form
     * 				the form
     * @return true if the user can access for manage the given resource, false otherwise
     */
    public static boolean isAuthorized( FormResponse formResponse, LuteceUser user, Form form )
    {
        boolean userOwnsReponse = user != null && formResponse.getGuid( ) != null && user.getName( ).equals( formResponse.getGuid( ) );

        if( user != null && form != null && form.isAccessToResponsesByRole( ) && formResponse.getRole() != null  ) 
        {           
            	return isUserHasRole( user, formResponse.getRole( ) ) && formResponse.getFormId() == form.getId( );
        }
        
        return userOwnsReponse && ( form != null && !form.isAccessToResponsesByRole( )) && formResponse.getFormId() == form.getId( ); 
    }
    
   /**
    * Filter formResponse by access rights for LuteceUser
    * @param formResponseList the list of fromResponse objects
    * @param user the luteceUser
    * @return list of FormResponse objects filtered
    */
    public static List<FormResponse> filterFormResponseForLuteceUser( List<FormResponse> formResponseList, LuteceUser user )
    {

        List<FormResponse> formResponseResult= new ArrayList<>( );
        if( CollectionUtils.isNotEmpty( formResponseList) ) 
        {
        	List<Form> listForm=FormHome.getFormByPrimaryKeyList( formResponseList.stream()
        			.map( FormResponse::getFormId )
        			.collect(ArrayList<Integer>::new, ArrayList::add, ArrayList::addAll));
        	
        	List<Integer>  listIdFormByRole=listForm.stream()
        					 .filter(Form::isAccessToResponsesByRole )
        					 .map(Form::getId )
        					 .collect(ArrayList<Integer>::new, ArrayList::add, ArrayList::addAll);
        	
        	formResponseList.forEach(( FormResponse frmRsp ) -> {
        		if( isAuthorized( listIdFormByRole,  frmRsp,  user ))
        		{
        			formResponseResult.add( frmRsp );
        		}
        	});
        }
        return formResponseResult;
    }
    /**
     * Filter and build formResponseData by access rights for LuteceUser
     * @param formResponseList the list of fromResponse objects
     * @param user the luteceUser
     * @return list of FormResponseData objects builded
     */
    public static List<FormResponseData> filterFormResponseListForLuteceUser( List<FormResponse> formResponseList, LuteceUser user )
    {
        List<FormResponseData> formResponseResult= new ArrayList<>( );
        if( CollectionUtils.isNotEmpty( formResponseList) ) 
        {
        	List<Form> listForm=FormHome.getFormByPrimaryKeyList( formResponseList.stream()
        			.map( FormResponse::getFormId )
        			.collect(ArrayList<Integer>::new, ArrayList::add, ArrayList::addAll));
        	
        	List<Integer>  listIdFormByRole=listForm.stream()
        					 .filter(Form::isAccessToResponsesByRole )
        					 .map(Form::getId )
        					 .collect(ArrayList<Integer>::new, ArrayList::add, ArrayList::addAll);
        	
        	formResponseList.forEach(( FormResponse frmRsp ) -> {
        		if( isAuthorized( listIdFormByRole,  frmRsp,  user ))
        		{
        			formResponseResult.add( buildFormResponseData(  frmRsp, listForm.stream().filter(frm->frm.getId()==frmRsp.getFormId()).findAny( )) );
        		}
        	});
        }
        return formResponseResult;
    }
    /**
     * Get FormResponse list By Role And Guid
     * @param user the LuteceUser
     * @return FormResponse objects list
     */
    public static List<FormResponse> getFormResponseListByRoleAndGuid( LuteceUser user )
    {
        List<FormResponse> formResponseListByGuid = FormResponseHome.getFormResponseByGuid( user.getName( ) );
        String[] userRoles=  SecurityService.getInstance().getRolesByUser(user);
        userRoles= (userRoles!= null && userRoles.length != 0) ? userRoles:user.getRoles( ); 
		List<FormResponse> formResponseList= (userRoles==null)? new ArrayList<>( ):FormResponseHome.getFormResponseByRole(Arrays.asList( userRoles ));
		
        formResponseListByGuid.forEach( (FormResponse formResponse) ->{
			if(formResponseList.stream().noneMatch( response -> response.getId() == formResponse.getId() )) 
			{
				formResponseList.add( formResponse );
			}
		});	
		return formResponseList ;
    }
    
    /**
     * Build FormResponseData
     * @param formResponse the from response
     * @param form the form
     * @return the FormResponseData builded
     */
    public static FormResponseData buildFormResponseData( FormResponse formResponse, Optional<Form> form)
    {
    	    IStateService stateService = SpringContextService.getBean( StateService.BEAN_SERVICE );

	        FormResponseData data = new FormResponseData( );
	        data.setIdFormResponse( formResponse.getId( ) );
	        data.setDateUpdate( new Date( formResponse.getUpdate( ).getTime( ) ) );
	        if ( form.isPresent())
	        {
	        	data.setFormTitle( form.get( ).getTitle( ) );
		        
		        if ( stateService != null )
		        {
		            State formResponseState = stateService.findByResource( formResponse.getId( ), FormResponse.RESOURCE_TYPE, form.get().getIdWorkflow( ) );
		            if ( formResponseState != null )
		            {
		                data.setWorkflowState( formResponseState.getName( ) );
		            }
		        }
	        }
	    return data;
    }
    
  /**
   * Build next Step object
   * @param nIdCurrentStep the id current step
   * @param errorMessageList the error message list
   * @param formResponseManager the formResponseManager
   * @return Step object
   */
    public static Step getNextStep( int nIdCurrentStep, List<String> errorMessageList, FormResponseManager formResponseManager, Locale locale )
    {
        List<Transition> listTransition = TransitionHome.getTransitionsListFromStep( nIdCurrentStep );

        if ( listTransition == null || listTransition.isEmpty() )
        {
            String msg = I18nService.getLocalizedString( FormsConstants.MESSAGE_ERROR_NO_NEXT_LINK, locale );
            errorMessageList.add( msg );
            return null;
        }

        for ( Transition transition : listTransition )
        {
            List<Control> listTransitionControl = ControlHome.getControlByControlTargetAndType( transition.getId( ), ControlType.TRANSITION );
            boolean controlsValidated = true;

            if ( listTransitionControl.isEmpty( ) )
            {
                return StepHome.findByPrimaryKey( transition.getNextStep( ) );
            }

            for ( Control transitionControl : listTransitionControl )
            {
                Question targetQuestion = QuestionHome.findByPrimaryKey( transitionControl.getIdFirstQuestion( ) );
                Step stepTarget = ( targetQuestion == null ) ? null : StepHome.findByPrimaryKey( targetQuestion.getIdStep( ) );

                if ( stepTarget == null )
                {
                    // a control that cannot be evaluated is left out, the way a control naming an unknown validator already is a few lines below :
                    // treating it as unsatisfied would make the step impassable for every user of the form
                    AppLogService.error( "Forms : the transition control {} is driven by no existing question, it is left out of the transition decision",
                            transitionControl.getId( ) );

                    continue;
                }

                List<FormQuestionResponse> listQuestionResponse = formResponseManager.findResponsesFor( stepTarget ).stream( )
                        .filter( q -> transitionControl.getListIdQuestion( ).stream( ).anyMatch( t -> t.equals( q.getQuestion( ).getId( ) ) ) )
                        .collect( Collectors.toList( ) );

                IValidator validator = EntryServiceManager.getInstance( ).getValidator( transitionControl.getValidatorName( ) );
                if ( validator != null && !validator.validate( listQuestionResponse, transitionControl ) )
                {
                    controlsValidated = false;
                    errorMessageList.add( transitionControl.getErrorMessage( ) );
                    break;
                }
            }

            if ( controlsValidated )
            {
                return StepHome.findByPrimaryKey( transition.getNextStep( ) );
            }
        }

        return null;
    }   
    
    /**
     * Populate form with Physical File logo and number of response
     * @param form the form object
     */
    public static void populateFormWithLogoAndNumberResponse( Form form )
    {
        if ( form.isCountResponses( ) )
        {
            form.setCurrentNumberResponse( FormHome.getNumberOfResponseForms( form.getId( ) ) );
        }
        if ( form.getLogo( ) != null )
        {
            File logo = FileHome.findByPrimaryKey( form.getLogo( ).getIdFile( ) );

            if ( logo != null && logo.getPhysicalFile( ) != null )
            {
                logo.setPhysicalFile( PhysicalFileHome.findByPrimaryKey( logo.getPhysicalFile( ).getIdPhysicalFile( ) ) );
            }

            form.setLogo( logo );
        }
    }

    /**
     * @param request
     *            The Http request
     * @param bValidateQuestionStep
     *            valid question ton next step
     * @return 
     * 
     * @throws QuestionValidationException
     *             if there is at least one question not valid
     */
    public static void fillResponseManagerWithResponses( HttpServletRequest request, boolean bValidateQuestionStep, FormResponseManager formResponseManager, List<Question> listQuestionStep, boolean displayInBO ) throws QuestionValidationException
    {
        boolean bValidStep = true;
        List<FormQuestionResponse> listResponsesTemp = new ArrayList<>( );

        int nIdStep = listQuestionStep.isEmpty( ) ? 0 : listQuestionStep.get( 0 ).getIdStep( );
        Step stepCurrent = ( nIdStep == 0 ) ? null : StepHome.findByPrimaryKey( nIdStep );
        int nIdForm = ( stepCurrent == null ) ? 0 : stepCurrent.getIdForm( );

        // Conditions may reference questions of the other steps : their responses are part of the evaluation context,
        // as for the display of the step (CompositeQuestionDisplay)
        List<FormQuestionResponse> listConditionContext = formResponseManager.findAllResponses( ).stream( )
                .filter( response -> response.getIdStep( ) != nIdStep )
                .collect( Collectors.toList( ) );

        for ( Question question : listQuestionStep )
        {

            question.setIsVisible( isQuestionConditionallyVisible( question, listConditionContext, nIdForm ) );

            IEntryDataService entryDataService = EntryServiceManager.getInstance( ).getEntryDataService( question.getEntry( ).getEntryType( ) );
            if ( question.getEntry( ).isOnlyDisplayInBack( ) )
            {
            	if ( displayInBO )
            	{
            		question.setIsVisible( true );
            	}
            	else
            	{
            		continue;
            	}
            }
            
            if ( entryDataService == null )
            {
            	continue;
            }

            FormQuestionResponse formQuestionResponse = entryDataService.createResponseFromRequest( question, request,
                    question.isVisible( ) && bValidateQuestionStep );

            if ( formQuestionResponse.hasError( ) )
            {
                bValidStep = false;
            }

            listResponsesTemp.add( formQuestionResponse );
            listConditionContext.add( formQuestionResponse );
        }
        
        for ( FormQuestionResponse formQuestionResponse : listResponsesTemp )
        {
        	if ( bValidateQuestionStep )
        	{
	        	List<Control> listControl = ControlHome.getControlByQuestionAndType( formQuestionResponse.getQuestion( ).getId( ), ControlType.VALIDATION.getLabel( ) );
	        	
	        	for ( Control control : listControl )
	            {
	                IValidator validator = EntryServiceManager.getInstance( ).getValidator( control.getValidatorName( ) );
	                if ( !validator.validate( filterListResponse(listResponsesTemp,formQuestionResponse) , control ) )
	                {
	                	GenericAttributeError error = new GenericAttributeError( );
	
	                    error.setIsDisplayableError( true );
	                    error.setErrorMessage( control.getErrorMessage( ) );
	
	                    formQuestionResponse.setError( error );
	
	                    break;
	                }
	            }
        	}
        	
        	if ( formQuestionResponse.hasError( ) )
            {
                bValidStep = false;
            }
        }

        formResponseManager.addResponses( listResponsesTemp );

        if ( !bValidStep )
        {
            throw new QuestionValidationException( );
        }        
    }


    /**
     * Computes, server-side, whether a question with conditional display rules should be considered visible.
     *
     * @param question the question being evaluated
     * @param listResponsesTemp the responses already built for this step and the responses of the other validated steps
     * @param nIdForm the id of the form the question belongs to
     * @return {@code true} if the question has no conditional display rule, or if its rule(s) are satisfied;
     *         {@code false} otherwise
     */
    static boolean isQuestionConditionallyVisible( Question question, List<FormQuestionResponse> listResponsesTemp, int nIdForm )
    {
        FormDisplay formDisplay = FormDisplayHome.getFormDisplayByFormStepAndComposite( nIdForm, question.getIdStep( ), question.getId( ) );

        if ( formDisplay == null )
        {
            return true;
        }

        List<Control> listConditionalControl = ControlHome.getControlByControlTargetAndType( formDisplay.getId( ), ControlType.CONDITIONAL );

        if ( listConditionalControl.isEmpty( ) )
        {
            return true;
        }

        int nValidControlsCount = 0;
        int nNotValidControlsCount = 0;
        int nIdControlGroup = 0;

        for ( Control control : listConditionalControl )
        {
            nIdControlGroup = control.getIdControlGroup( );

            IValidator validator = EntryServiceManager.getInstance( ).getValidator( control.getValidatorName( ) );

            if ( validator != null )
            {
                List<FormQuestionResponse> listControllingResponses = listResponsesTemp.stream( )
                        .filter( response -> control.getListIdQuestion( ).contains( response.getQuestion( ).getId( ) ) )
                        .collect( Collectors.toList( ) );

                if ( isConditionMet( question, control, validator, listControllingResponses ) )
                {
                    nValidControlsCount++;
                }
                else
                {
                    nNotValidControlsCount++;
                }
            }

        }

        ControlGroup controlGroup = ControlGroupHome.findByPrimaryKey( nIdControlGroup ).orElse( null );
        boolean bIsOrOperator = controlGroup != null && LogicalOperator.OR.getLabel( ).equals( controlGroup.getLogicalOperator( ).getLabel( ) );

        return bIsOrOperator ? ( nValidControlsCount > 0 ) : ( nNotValidControlsCount == 0 );
    }

    /**
     * Tells whether a conditional display control is met.
     * <p>
     * When the controlling question is on the same step as the question, a hidden or unanswered controlling question cannot
     * satisfy the condition, like on client side : the validators return true for an empty response ("vacuous truth"). When it
     * is on another step, the validator is applied as is, like {@code CompositeQuestionDisplay} does to display the question.
     *
     * @param question
     *            the question displayed under condition
     * @param control
     *            the conditional control
     * @param validator
     *            the validator of the control
     * @param listControllingResponses
     *            the responses to the questions of the control
     * @return {@code true} if the condition is met, {@code false} otherwise
     */
    private static boolean isConditionMet( Question question, Control control, IValidator validator, List<FormQuestionResponse> listControllingResponses )
    {
        boolean bIsSameStep = listControllingResponses.stream( ).anyMatch( response -> response.getQuestion( ).getIdStep( ) == question.getIdStep( ) );

        if ( !bIsSameStep )
        {
            return validator.validate( listControllingResponses, control );
        }

        List<FormQuestionResponse> listFilledResponses = listControllingResponses.stream( )
                .filter( response -> response.getQuestion( ).isVisible( ) && isResponseFilled( response ) )
                .collect( Collectors.toList( ) );

        return !listFilledResponses.isEmpty( ) && validator.validate( listFilledResponses, control );
    }

    /**
     * Tells whether a form question response carries at least one filled value (a selected choice, a text or a file)
     *
     * @param formQuestionResponse
     *            the form question response
     * @return {@code true} if at least one response is filled, {@code false} otherwise
     */
    private static boolean isResponseFilled( FormQuestionResponse formQuestionResponse )
    {
        List<Response> listResponse = formQuestionResponse.getEntryResponse( );

        return listResponse != null && listResponse.stream( )
                .anyMatch( response -> ( response.getField( ) != null && response.getField( ).getIdField( ) > 0 )
                        || StringUtils.isNotBlank( response.getResponseValue( ) ) || response.getFile( ) != null );
    }

    /**
     * If there are multiple answers for the same question ID, keep only the one with the same iteration number as the main response you want to process
     *
     * @param allFormQuestion All Form Response
     * @param currentFormQuestionResponse The form response to validate
     * @return the list of filtered response to analyse
     */
    private static List<FormQuestionResponse> filterListResponse( List<FormQuestionResponse> allFormQuestion,
                                                                  FormQuestionResponse currentFormQuestionResponse )
    {
        List<FormQuestionResponse> listResponsesTemp = new ArrayList<>( );
        int iterationNumber = currentFormQuestionResponse.getQuestion().getIterationNumber();

        Set<Integer> listIdQuestion = allFormQuestion.stream().map(r -> r.getQuestion().getId()).collect(Collectors.toSet());

        for ( Integer idQuestion : listIdQuestion )
        {
            FormQuestionResponse responseQuestion = allFormQuestion.stream().filter(r ->
                    r.getQuestion()!=null
                    && r.getQuestion().getId()==idQuestion
                    && r.getQuestion().getIterationNumber()==iterationNumber).findFirst().orElse(null);
            if ( responseQuestion == null)
            {
                responseQuestion = allFormQuestion.stream().filter(r ->
                                r.getQuestion()!=null
                                && r.getQuestion().getId()==idQuestion
                                && r.getQuestion().getIterationNumber()==0).findFirst().orElse(null);

            }
            if ( responseQuestion !=null )
            {
                listResponsesTemp.add( responseQuestion );
            }
        }

        return listResponsesTemp;
    }
    
    public static synchronized Object getLockOnForm( Form form )
    {
        _lockFormId.putIfAbsent( form.getId( ), new Object( ) );
        return _lockFormId.get( form.getId( ) );
    } 
    /**
     * Increase the number of response of the Form
     * 
     * @param form
     */
    public static void increaseNumberResponse( Form form )
    {        
       if ( form.getMaxNumberResponse( ) != 0 )
       {
        	synchronized( FormsResponseUtils.getLockOnForm( form ) )
             {
        		// read the same way checkNumberMaxResponseForm does : get( ) alone returns null for a form this instance has not counted yet,
        		// and unboxing that null threw
        		int nNumberReponseForm = _responsePerFormMap.computeIfAbsent( form.getId( ), FormHome::getNumberOfResponseForms );
        		_responsePerFormMap.put( form.getId( ), nNumberReponseForm + 1 );
              }
        }
        
    }

    /**
     * Take back a response that was counted for a form but never recorded.
     * 
     * The count is held in memory, not in the database, so a rollback does not undo it : whoever increased it has to put it back by hand, or the form
     * ends up refusing responses over a maximum it has not reached.
     * 
     * @param form
     *            the form the response was counted for
     */
    public static void decreaseNumberResponse( Form form )
    {
        if ( form.getMaxNumberResponse( ) != 0 )
        {
            synchronized( FormsResponseUtils.getLockOnForm( form ) )
            {
                Integer nNumberReponseForm = _responsePerFormMap.get( form.getId( ) );

                if ( nNumberReponseForm != null && nNumberReponseForm > 0 )
                {
                    _responsePerFormMap.put( form.getId( ), nNumberReponseForm - 1 );
                }
            }
        }
    }
    
    /**
     * check if form is reached the number max of response
     * 
     * @param form
     *            the form
     * @param request
     *            the request
     * @throws SiteMessageException
     *             the exception
     */
    public static boolean checkNumberMaxResponseForm( Form form )
    {
    	
	    if ( form.getMaxNumberResponse( ) != 0 )
	    {
	      	synchronized( FormsResponseUtils.getLockOnForm( form ) )
	        {
	      		// the database also holds what the other instances of a cluster recorded : the count in memory only knows this instance's. The
	      		// larger of the two is kept, so that a response counted here and not recorded yet is not forgotten
	      		int nNumberResponse = Math.max( _responsePerFormMap.getOrDefault( form.getId( ), 0 ), FormHome.getNumberOfResponseForms( form.getId( ) ) );
	      		_responsePerFormMap.put( form.getId( ), nNumberResponse );

	      		return nNumberResponse < form.getMaxNumberResponse( );
	        }
	    }
	    return true;
    }
    
    /**
     * check if user can answer the form again
     * 
     * @param form
     *            the form
     * @param request
     *            the request
     * @throws SiteMessageException
     */
    public static boolean checkIfUserResponseForm( Form form, String strGuid )
    {
        if ( strGuid != null && form.isAuthentificationNeeded( ) && form.isOneResponseByUser( ) )
        {
        		return ( FormHome.getNumberOfResponseFormByUser( form.getId( ), strGuid ) < NumberUtils.INTEGER_ONE );
        }
        return true;
    }
    
    /**
     * Builds the HTML for the specified list of steps
     * 
     * @param request
     *            The request
     * @param listStep
     *            The list of steps
     * @return the list of HTML
     */
    public static List<String> buildStepsHtml( HttpServletRequest request, List<Step> listStep, FormResponseManager formResponseManager, boolean frontOffice )
    {
        List<String> listFormDisplayTrees = new ArrayList<>( );

        for ( Step step : listStep )
        {
            StepDisplayTree stepDisplayTree = new StepDisplayTree( step.getId( ), formResponseManager.getFormResponse( ) );

            listFormDisplayTrees.add( stepDisplayTree.getCompositeHtml( request, formResponseManager.findResponsesFor( step ), frontOffice ? getLocaleFO( request ) : AdminUserService.getLocale( request ),
            		frontOffice ? DisplayType.READONLY_FRONTOFFICE: DisplayType.READONLY_BACKOFFICE ) );
        }

        return listFormDisplayTrees;
    }
    
    public static Locale getLocaleFO( HttpServletRequest request )
    {
        return LocaleService.getContextUserLocale( request );
    }
  
    /**
     * Checks that the current user is associated to a given role
     * 
     * @param user
     *            The user
     * @param strRole
     *            The role name
     * @return Returns true if the user is associated to the role, otherwise false
     */
    private static boolean isUserHasRole( LuteceUser user, String strRole  )
    {
    	return user.getLuteceAuthenticationService( ).isUserInRole( user, null, strRole);
    }
    
    private static boolean isAuthorized( List<Integer> listIdFormByRole, FormResponse formResponse, LuteceUser user )
    {
    	return (listIdFormByRole.contains( formResponse.getFormId( )) && formResponse.getRole() != null && isUserHasRole(user, formResponse.getRole( ) )) 
				|| (!listIdFormByRole.contains( formResponse.getFormId( )) && user.getName().equals(formResponse.getGuid( )));
    }
    /**
     * Build FormsResponse file url. This url is only used for FO
     * @param nIdFormQuestionResponse the forms question response
     * @param nIdFile the file id
     * @return the url builded 
     */
    public static String buildFileUrl(int nIdFormQuestionResponse, int nIdFile) 
    {
    	UrlItem url = new UrlItem( getRootUrl( ) + FormsConstants.FORMS_FILE_URL_FO );
        url.addParameter( FormsConstants.PARAMETER_ID_FORM_QUESTION_REPONSE, nIdFormQuestionResponse );
        url.addParameter( FormsConstants.PARAMETER_ID_FILE, nIdFile );

        return url.getUrl( );
    }
    /**
     * Build FormsResponse FO url.
     * @param nIdFormQuestionResponse the forms question response
     * @param nIdFile the file id
     * @return the url builded 
     */
    public static String buildFormsResponseFOUrl(int nIdFormResponse) 
    {
    	UrlItem url = new UrlItem( getRootUrl( ) + AppPathService.getPortalUrl( ) );
        url.addParameter( MVCUtils.PARAMETER_PAGE, FormResponseXPage.XPAGE_NAME );
        url.addParameter( MVCUtils.PARAMETER_VIEW, FormResponseXPage.VIEW_FORM_RESPONSE );
        url.addParameter( FormsConstants.PARAMETER_ID_RESPONSE, nIdFormResponse );

        return url.getUrl( );
    }
    /**
     * Return the url of the Root of the webapp
     * 
     * @return strBase the webapp url
     */
    public static String getRootUrl( )
    {
        String strBaseUrl = AppPropertiesService.getProperty( FormsConstants.PROPERTY_BASE_URL );

        if ( StringUtils.isBlank( strBaseUrl ) )
        {
            strBaseUrl = AppPropertiesService.getProperty( FormsConstants.PROPERTY_PROD_URL );
        }

        if ( !strBaseUrl.endsWith( "/" ) )
        {
            strBaseUrl = strBaseUrl + "/";
        }
        strBaseUrl = StringUtils.isBlank( strBaseUrl ) ? "" : strBaseUrl;
        return strBaseUrl;
    }
    
}
