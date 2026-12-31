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
package fr.paris.lutece.plugins.forms.service;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.Collectors;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Event;
import jakarta.inject.Inject;
import jakarta.inject.Named;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.transaction.Transactional;

import org.apache.commons.collections4.ListUtils;
import org.apache.commons.collections.CollectionUtils;
import org.apache.commons.lang3.StringUtils;

import fr.paris.lutece.portal.business.file.File;
import fr.paris.lutece.api.user.User;
import fr.paris.lutece.plugins.forms.business.FormDisplayHome;
import fr.paris.lutece.plugins.forms.business.CompositeDisplayType;
import fr.paris.lutece.plugins.forms.business.Form;
import fr.paris.lutece.plugins.forms.business.FormDisplay;
import fr.paris.lutece.plugins.forms.business.FormHome;
import fr.paris.lutece.plugins.forms.business.portlet.FormsListPortletHome;
import fr.paris.lutece.plugins.forms.business.FormMessageHome;
import fr.paris.lutece.plugins.forms.business.FormQuestionResponse;
import fr.paris.lutece.plugins.forms.business.FormQuestionResponseHome;
import fr.paris.lutece.plugins.forms.business.FormResponse;
import fr.paris.lutece.plugins.forms.business.FormResponseFilter;
import fr.paris.lutece.plugins.forms.business.FormResponseHome;
import fr.paris.lutece.plugins.forms.business.FormResponseStep;
import fr.paris.lutece.plugins.forms.business.FormResponseStepHome;
import fr.paris.lutece.plugins.forms.business.Question;
import fr.paris.lutece.plugins.forms.business.QuestionHome;
import fr.paris.lutece.plugins.forms.business.Step;
import fr.paris.lutece.plugins.forms.business.StepHome;
import fr.paris.lutece.plugins.forms.business.export.FormExportConfigHome;
import fr.paris.lutece.plugins.forms.exception.LockException;
import fr.paris.lutece.plugins.forms.exception.FormResponseAlreadySubmittedException;
import fr.paris.lutece.plugins.forms.exception.MaxFormResponseException;
import fr.paris.lutece.plugins.forms.exception.QuotaLockTimeoutException;
import fr.paris.lutece.plugins.forms.service.event.FormResponseEvent;
import fr.paris.lutece.plugins.forms.service.lock.FormsDistributedLockManager;
import fr.paris.lutece.plugins.forms.service.lock.LockResult;
import fr.paris.lutece.plugins.forms.service.workflow.IFormWorkflowService;
import fr.paris.lutece.plugins.forms.util.FormsConstants;
import fr.paris.lutece.plugins.forms.util.FormsResponseUtils;
import fr.paris.lutece.plugins.forms.web.CompositeGroupDisplay;
import fr.paris.lutece.plugins.forms.web.CompositeQuestionDisplay;
import fr.paris.lutece.plugins.forms.web.FormResponseManager;
import fr.paris.lutece.plugins.forms.web.ICompositeDisplay;
import fr.paris.lutece.plugins.forms.web.StepDisplayTree;
import fr.paris.lutece.plugins.forms.web.admin.MultiviewFormResponseDetailsJspBean;
import fr.paris.lutece.plugins.forms.web.entrytype.IEntryDataService;
import fr.paris.lutece.plugins.genericattributes.business.Entry;
import fr.paris.lutece.plugins.genericattributes.business.EntryHome;
import fr.paris.lutece.plugins.genericattributes.business.FieldHome;
import fr.paris.lutece.plugins.genericattributes.business.Response;
import fr.paris.lutece.plugins.genericattributes.business.ResponseFilter;
import fr.paris.lutece.plugins.genericattributes.business.ResponseHome;
import fr.paris.lutece.plugins.genericattributes.service.entrytype.AbstractEntryTypeFile;
import fr.paris.lutece.plugins.genericattributes.service.entrytype.AbstractEntryTypeGalleryImage;
import fr.paris.lutece.plugins.genericattributes.service.entrytype.AbstractEntryTypeImage;
import fr.paris.lutece.plugins.genericattributes.service.entrytype.EntryTypeServiceManager;
import fr.paris.lutece.plugins.genericattributes.service.entrytype.IEntryTypeService;
import fr.paris.lutece.plugins.genericattributes.util.GenericAttributesUtils;
import fr.paris.lutece.portal.service.event.AsyncEvents;
import fr.paris.lutece.portal.business.file.FileHome;
import fr.paris.lutece.portal.business.user.AdminUser;
import fr.paris.lutece.portal.service.admin.AdminUserService;
import fr.paris.lutece.portal.service.event.EventAction;
import fr.paris.lutece.portal.service.event.Type.TypeQualifier;
import fr.paris.lutece.portal.service.rbac.RBACService;
import fr.paris.lutece.portal.service.util.RepeatedErrorLog;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import fr.paris.lutece.portal.service.workgroup.AdminWorkgroupService;
import fr.paris.lutece.util.sql.TransactionManager;

/**
 * This is the service class related to the form
 */
@ApplicationScoped
public class FormService
{
    private static final Logger LOGGER = LogManager.getLogger( );
    private static final RepeatedErrorLog REFUSED_RESPONSES = new RepeatedErrorLog( LOGGER );
    public static final String BEAN_NAME = "forms.formService";

    private static final String QUOTA_LOCK_PREFIX = "forms.quota.form.";
    private static final long QUOTA_LOCK_TIMEOUT_MS = 30_000L;
    // A submission holds the lock for the count, the insert and the commit: concurrent submissions wait their turn
    // (bounded wait, growing backoff with jitter so that instances do not retry in step)
    private static final long QUOTA_LOCK_MAX_WAIT_MS = 10_000L;
    private static final long QUOTA_LOCK_MIN_BACKOFF_MS = 50L;
    private static final long QUOTA_LOCK_MAX_BACKOFF_MS = 500L;

    @Inject
    private IFormWorkflowService _formWorkflowService;

    @Inject
    private Event<FormResponseEvent> _formResponseEvent;

    @Inject
    private StepService _stepService;

    @Inject
    private EntryServiceManager _entryServiceManager;

    @Inject
    @Named( "forms.luceneLockManager" )
    private FormsDistributedLockManager _distributedLockManager;

    /**
     * Saves the specified form
     *      * 
     * @param form
     *            the form to save
     * @param formResponse
     *            the form response to save
     * @throws MaxFormResponseException 
     * 			 the MaxFormResponseException Runtime Exception
     *             <p>When the response is not saved, it gets back its identifier and its draft state: the user may send the same object again from the
     *             session, and it must not be taken for a response already saved. Do not call this method in a transaction already open: the commit would
     *             be done by the caller, and its failure would not restore the response.</p>
     */
    public void saveForm( Form form, FormResponse formResponse )
    {
        // A new response, or a draft submitted now, counts in the quotas; the update of a submitted response does not
        StateBeforeSave stateBefore = new StateBeforeSave( formResponse );
        boolean bNewFinalResponse = ( formResponse.getId( ) <= 0 ) || formResponse.isFromSave( );
        boolean quotaGuarded = ( form.getMaxNumberResponse( ) != 0 || form.isOneResponseByUser( ) ) && bNewFinalResponse;

        try
        {
            if ( quotaGuarded )
            {
                saveFormUnderQuotaLock( form, formResponse );
            }
            else
            {
                saveFormInTransaction( formResponse );
            }
        }
        catch( RuntimeException e )
        {
            stateBefore.restore( );
            throw e;
        }

        fireFormResponseEventCreation( formResponse );
    }

    /**
     * Quota-protected path: acquire a cluster-wide lock scoped to this form, then
     * re-check the quota against the database (the only source of truth) and
     * persist the response inside a single transaction. The lock covers the
     * check + insert + commit so the next instance can only observe committed rows.
     */
    private void saveFormUnderQuotaLock( Form form, FormResponse formResponse )
    {
        LockResult lockResult = acquireQuotaLock( form );
        try
        {
            TransactionManager.beginTransaction( FormsPlugin.getPlugin( ) );
            try
            {
                if ( !FormsResponseUtils.checkNumberMaxResponseForm( form ) )
                {
                    throw new MaxFormResponseException(
                            "The maximum number of response has been reached for the form " + form.getId( ) );
                }
                if ( !FormsResponseUtils.checkIfUserResponseForm( form, formResponse.getGuid( ) ) )
                {
                    throw new MaxFormResponseException(
                            "The maximum number of response has been reached for this user on the form " + form.getId( ) );
                }
                saveForm( formResponse );
                TransactionManager.commitTransaction( FormsPlugin.getPlugin( ) );
            }
            catch ( Exception e )
            {
                TransactionManager.rollBack( FormsPlugin.getPlugin( ) );
                throw e;
            }
        }
        finally
        {
            releaseQuotaLock( lockResult );
        }
    }

    private void saveFormInTransaction( FormResponse formResponse )
    {
        TransactionManager.beginTransaction( FormsPlugin.getPlugin( ) );
        try
        {
            saveForm( formResponse );
            TransactionManager.commitTransaction( FormsPlugin.getPlugin( ) );
        }
        catch ( Exception e )
        {
            TransactionManager.rollBack( FormsPlugin.getPlugin( ) );
            throw e;
        }
    }

    /**
     * Acquire the quota lock for this form. Waits on contention so that simultaneous submissions serialise cleanly; gives up after
     * a bounded wait and treats sustained contention as if the quota were reached (safer than accepting an unguarded insert).
     * The lock is acquired outside any transaction (autocommit), so that the lock row is visible to the other instances.
     */
    private LockResult acquireQuotaLock( Form form )
    {
        String lockName = QUOTA_LOCK_PREFIX + form.getId( );
        LockException lastFailure = null;
        long lDeadline = System.currentTimeMillis( ) + QUOTA_LOCK_MAX_WAIT_MS;
        long lBackoff = QUOTA_LOCK_MIN_BACKOFF_MS;
        while ( true )
        {
            try
            {
                return _distributedLockManager.acquireLock( lockName, QUOTA_LOCK_TIMEOUT_MS );
            }
            catch ( LockException e )
            {
                lastFailure = e;
                if ( System.currentTimeMillis( ) + lBackoff > lDeadline )
                {
                    break;
                }
                try
                {
                    Thread.sleep( lBackoff / 2 + ThreadLocalRandom.current( ).nextLong( lBackoff / 2 + 1 ) );
                    lBackoff = Math.min( lBackoff * 2, QUOTA_LOCK_MAX_BACKOFF_MS );
                }
                catch ( InterruptedException ie )
                {
                    Thread.currentThread( ).interrupt( );
                    throw new MaxFormResponseException(
                            "Interrupted while acquiring quota lock for form " + form.getId( ), ie );
                }
            }
        }
        REFUSED_RESPONSES.warnWithoutException( String.valueOf( form.getId( ) ), "Form " + form.getId( )
                + ": a response is refused and must be sent again, the quota lock was not obtained in time (too many responses at the same time, or the instance is stopping)", lastFailure );
        throw new QuotaLockTimeoutException(
                "Could not acquire quota lock for form " + form.getId( ) + " (contention timeout)", lastFailure );
    }

    private void releaseQuotaLock( LockResult lockResult )
    {
        if ( lockResult == null )
        {
            return;
        }
        try
        {
            _distributedLockManager.releaseLock( lockResult );
        }
        catch ( LockException e )
        {
            LOGGER.error( "Failed to release quota lock {}", lockResult.getNameLock( ), e );
        }
    }
    /**
     * Save the response of form
     * 
     *  @param formResponse
     *            The FormResponse
      * @throws MaxFormResponseException 
     * 			 the MaxFormResponseException Runtime Exception
     */
    public void saveFormResponse( FormResponse formResponse )
    {	
    	saveForm( FormHome.findByPrimaryKey( formResponse.getFormId( ) ), formResponse );
    }

    /**
     * Process action on form creation
     *
     * @param form
     *            the workflow form
     * @param formResponse
     *            the form response
     */
    public void processFormAction( Form form, FormResponse formResponse )
    {
        _formWorkflowService.doProcessActionOnFormCreation( form, formResponse );
        fireFormResponseEventUpdate( formResponse );
    }

    /**
     * Filters the responses to keep the final responses
     * 
     * @param formResponse
     *            the form response containing the responses to filter
     */
    private void filterFinalSteps( FormResponse formResponse )
    {
        formResponse.setSteps(
                formResponse.getSteps( ).stream( ).filter( step -> step.getOrder( ) != FormsConstants.ORDER_NOT_SET ).collect( Collectors.toList( ) ) );
    }
    /**
     * Saves the form
     * @param formResponse
     */
    private void saveForm(FormResponse formResponse) 
    {
        // A draft becomes final only if it is still a draft in the database: it may have been submitted or reset from another session
        if ( formResponse.getId( ) > 0 && formResponse.isFromSave( ) )
        {
            formResponse.setFromSave( Boolean.FALSE );
            if ( !FormResponseHome.updateIfDraft( formResponse ) )
            {
                formResponse.setFromSave( Boolean.TRUE );
                throw new FormResponseAlreadySubmittedException( "The draft " + formResponse.getId( ) + " has been submitted or removed meanwhile" );
            }
        }
    	formResponse.setFromSave( Boolean.FALSE );	
        filterFinalSteps( formResponse );
        save( formResponse );
        saveFormResponseSteps( formResponse );
    }
    /**
     * Saves the form response
     * 
     * @param formResponse
     *            the form response to save
     */
    private void save( FormResponse formResponse )
    {
        if ( formResponse.getId( ) > 0 )
        {
            FormResponseHome.update( formResponse );

            for ( FormQuestionResponse formQuestionResponse : FormQuestionResponseHome.getFormQuestionResponseListByFormResponse( formResponse.getId( ) ) )
            {
                FormQuestionResponseHome.remove( formQuestionResponse );
            }

            FormResponseStepHome.removeByFormResponse( formResponse.getId( ) );
        }
        else
        {
        	FormResponseHome.create( formResponse );
        }
    }
    
    /**
     * Saves the form response
     * 
     * @param formResponse
     *            the form response to save
     */
    public void saveFormResponseWithoutQuestionResponse( FormResponse formResponse )
    {
        FormResponseHome.update( formResponse );
        fireFormResponseEventUpdate( formResponse, false );
    }

    /**
     * Saves the form response steps
     * 
     * @param formResponse
     *            the form response containing the form response steps to save
     */
    private void saveFormResponseSteps( FormResponse formResponse )
    {
        for ( FormResponseStep formResponseStep : formResponse.getSteps( ) )
        {
            formResponseStep.setFormResponseId( formResponse.getId( ) );

            saveFormQuestionResponse( formResponseStep );

            FormResponseStepHome.create( formResponseStep );
        }
    }

    /**
     * Saves the form question responses of the specified step
     * 
     * @param formResponseStep
     *            the form response step containing the form questions responses to save
     */
    private void saveFormQuestionResponse( FormResponseStep formResponseStep )
    {
        for ( FormQuestionResponse formQuestionResponse : formResponseStep.getQuestions( ) )
        {
            Question question = formQuestionResponse.getQuestion( );

            if ( question != null && question.isVisible( ) )
            {
                IEntryDataService dataService = _entryServiceManager.getEntryDataService( question.getEntry( ).getEntryType( ) );
                formQuestionResponse.setIdFormResponse( formResponseStep.getFormResponseId( ) );
                dataService.save( formQuestionResponse );
            }
        }
    }

    /**
     * Saves the specified form for a backup. When it is not saved, the response gets back its identifier and its draft state, as in
     * {@link #saveForm(Form, FormResponse)}. The transaction is not the one of an annotation, whose commit is done after the end of the method. As for
     * saveForm, do not call this method in a transaction already open.
     * 
     * @param formResponse
     *            The form response to save
     */
    public void saveFormForBackup( FormResponse formResponse )
    {
        StateBeforeSave stateBefore = new StateBeforeSave( formResponse );

        TransactionManager.beginTransaction( FormsPlugin.getPlugin( ) );
        try
        {
            saveDraft( formResponse );
            TransactionManager.commitTransaction( FormsPlugin.getPlugin( ) );
        }
        catch( RuntimeException e )
        {
            TransactionManager.rollBack( FormsPlugin.getPlugin( ) );
            stateBefore.restore( );
            throw e;
        }
    }

    private void saveDraft( FormResponse formResponse )
    {
        formResponse.setFromSave( Boolean.TRUE );

        // An existing draft is saved only if it is still a draft in the database
        if ( formResponse.getId( ) > 0 && !FormResponseHome.updateIfDraft( formResponse ) )
        {
            throw new FormResponseAlreadySubmittedException( "The draft " + formResponse.getId( ) + " has been submitted or removed meanwhile" );
        }

        save( formResponse );
        saveFormResponseSteps( formResponse );
    }

    /**
     * Removes the specified form's backup
     * 
     * @param formResponse
     *            The form response to remove
     * @return true if it was removed, false if it is no longer a draft
     */
    @Transactional
    public boolean removeFormBackup( FormResponse formResponse )
    {
        // The flag of the response in memory may be stale: only a response that is still a draft in the database is removed
        if ( formResponse.getId( ) > 0 && FormResponseHome.removeIfDraft( formResponse.getId( ) ) )
        {
            for ( FormQuestionResponse formQuestionResponse : FormQuestionResponseHome.getFormQuestionResponseListByFormResponse( formResponse.getId( ) ) )
            {
                FormQuestionResponseHome.remove( formQuestionResponse );
            }

            FormResponseStepHome.removeByFormResponse( formResponse.getId( ) );
            return true;
        }
        return false;
    }

    /**
     * Removes all backup form responses (from_save = 1) linked to a given Form,
     * including their question responses
     *
     * @param nIdForm
     *            The identifier of the form
     */
    @Transactional
    public void removeBackupsByForm( int nIdForm )
    {
        FormResponseFilter filter = new FormResponseFilter( );
        filter.setIdForm( List.of( nIdForm ) );
        filter.setFromSave( true );
        List<FormResponse> listBackups = FormResponseHome.getFormResponseByFilter( filter );

        for ( FormResponse backup : listBackups )
        {
            for ( FormQuestionResponse formQuestionResponse : FormQuestionResponseHome.getFormQuestionResponseListByFormResponse( backup.getId( ) ) )
            {
                FormQuestionResponseHome.remove( formQuestionResponse );
            }

            FormResponseStepHome.removeByFormResponse( backup.getId( ) );
            FormResponseHome.remove( backup.getId( ) );
        }

        if ( !listBackups.isEmpty( ) )
        {
            LOGGER.info( "Form {}: its steps have changed, {} form response(s) saved but not submitted are removed", nIdForm, listBackups.size( ) );
        }
    }

    /**
     * Get the full children composite list of the given step
     * 
     * @param nIdStep
     *            The step primary key
     * @return the Html of the given step
     */
    public List<ICompositeDisplay> getStepCompositeList( int nIdStep )
    {
        StepDisplayTree displayTree = new StepDisplayTree( nIdStep );

        return displayTree.getCompositeList( );
    }

    /**
     * Get the right composite from the given formDisplay
     * 
     * @param formDisplay
     *            The formDisplay
     * @param formResponse
     *            the form response
     * @param nIterationNumber
     *            the iteration number
     * @return the right composite
     */
    public ICompositeDisplay formDisplayToComposite( FormDisplay formDisplay, FormResponse formResponse, int nIterationNumber )
    {
        ICompositeDisplay composite = null;
        if ( FormsConstants.COMPOSITE_GROUP_TYPE.equals( formDisplay.getCompositeType( ) ) )
        {
            composite = new CompositeGroupDisplay( formDisplay, formResponse, nIterationNumber );

        }
        else
            if ( FormsConstants.COMPOSITE_QUESTION_TYPE.equals( formDisplay.getCompositeType( ) ) )
            {
                composite = new CompositeQuestionDisplay( formDisplay, formResponse, nIterationNumber );
            }

        return composite;
    }

    /**
     * Remove a given Form, all its steps and composites, workflow resources. Also remove all the related formResponses, QuestionsResposes, EntryResponses and
     * entries. A deletion event is fired for each removed form response, as for a response removed alone, so that the indexes (elasticdata, search) drop
     * them.
     * 
     * @param nIdForm
     *            The identifier of the form to be deleted
     * @param adminUser
     *            the user
     * @return the number of responses removed with the form
     */
    @Transactional
    public int removeForm( int nIdForm, AdminUser adminUser )
    {
        List<Step> listStep = StepHome.getStepsListByForm( nIdForm );
        List<FormResponse> listFormResponse = FormResponseHome.selectAllFormResponsesUncompleteByIdForm( nIdForm );

        // the steps are locked as the form builder locks them (by increasing id): a display created or moved meanwhile in one of them is never left
        // behind the removal
        if ( TransactionManager.isTransactionInProgress( FormsPlugin.getPlugin( ) ) )
        {
            listStep.stream( ).mapToInt( Step::getId ).sorted( ).forEach( FormDisplayHome::lockStep );
        }

        for ( Step step : listStep )
        {
            _stepService.removeStep( step.getId( ) );
        }

        FormResponseHome.removeByForm( nIdForm );
        FormMessageHome.removeByForm( nIdForm );
        FormExportConfigHome.removeByForm( nIdForm );

        Form form = FormHome.findByPrimaryKey( nIdForm );
        if ( form.getLogo( ) != null )
        {
            FileHome.remove( form.getLogo( ).getIdFile( ) );
        }

        FormsListPortletHome.removeForm( nIdForm );
        FormHome.remove( nIdForm );

        // in every workflow, not only the current one of the form and its states this administrator can see : a response keeps its resources in
        // the workflow it went through
        _formWorkflowService.removeResourcesOfResponses( nIdForm, listFormResponse.stream( ).map( FormResponse::getId ).collect( Collectors.toList( ) ) );

        for ( FormResponse formResponse : listFormResponse )
        {
            fireFormResponseEventDelete( formResponse );
        }

        return listFormResponse.size( );
    }

    /**
     * Check if a user is authorized to access a File from its given identifier
     * 
     * @param request
     *            The request to use to retrieve information of the current user
     * @param nIdResponse
     *            The identifier of the Response which have the file
     * @param nIdFile
     *            The identifier of the file to access
     * @return the boolean which tell if the user is authorize to access the given File or not
     */
    public boolean isFileAccessAuthorized( HttpServletRequest request, int nIdResponse, int nIdFile )
    {
        boolean bFileAccessAuthorized = Boolean.FALSE;

        Response response = ResponseHome.findByPrimaryKey( nIdResponse );
        if ( response != null && response.getEntry( ) != null && response.getFile( ) != null && response.getFile( ).getIdFile( ) == nIdFile )
        {
            Entry entryResponse = EntryHome.findByPrimaryKey( response.getEntry( ).getIdEntry( ) );
            IEntryTypeService entryTypeService = EntryTypeServiceManager.getEntryTypeService( entryResponse );

            if ( ( entryTypeService instanceof AbstractEntryTypeFile || entryTypeService instanceof AbstractEntryTypeImage 
                   || entryTypeService instanceof AbstractEntryTypeGalleryImage ) && Form.RESOURCE_TYPE.equals( entryResponse.getResourceType( ) ) )
            {
                bFileAccessAuthorized = canUserAccessFile( request, entryResponse.getIdResource( ) );
            }
        }

        return bFileAccessAuthorized;
    }

    /**
     * Check if a user have all necessaries permissions to access to file in the formResponse details view
     * 
     * @param request
     *            The request to use to retrieve the user
     * @param nIdForm
     *            The identifier of the Form to use to check the permissions
     * @return true if the user can access File false if the user doesn't have necessary permissions
     */
    private boolean canUserAccessFile( HttpServletRequest request, int nIdForm )
    {
        boolean bUserAccessFile = Boolean.FALSE;

        AdminUser adminUser = AdminUserService.getAdminUser( request );
        if ( adminUser != null && adminUser.checkRight( MultiviewFormResponseDetailsJspBean.RIGHT_FORMS_MULTIVIEW ) )
        {
            Form form = FormHome.findByPrimaryKey( nIdForm );
            if ( form != null && AdminWorkgroupService.isAuthorized( form, (User) adminUser ) )
            {
                boolean bRbacModify = RBACService.isAuthorized( Form.RESOURCE_TYPE, Integer.toString( form.getId( ) ),
                        FormsResourceIdService.PERMISSION_MODIFY_FORM_RESPONSE, (User) adminUser );

                boolean bRbacManage = RBACService.isAuthorized( Form.RESOURCE_TYPE, Integer.toString( form.getId( ) ),
                        FormsResourceIdService.PERMISSION_MANAGE_FORM_RESPONSE, (User) adminUser );

                boolean bRbacView = RBACService.isAuthorized( Form.RESOURCE_TYPE, Integer.toString( form.getId( ) ),
                        FormsResourceIdService.PERMISSION_VIEW_FORM_RESPONSE, (User) adminUser );

                bUserAccessFile = bRbacModify || bRbacManage || bRbacView;
            }
        }

        return bUserAccessFile;
    }

    /**
     * Creates a {@code FormResponseManager} object from a back up
     * 
     * @param form
     *            The form
     * @param strUserGuid
     *            The user guid
     * @return the created {@code FormResponseManager} object
     */
    public FormResponseManager createFormResponseManagerFromBackUp( Form form, String strUserGuid )
    {
        FormResponseManager formResponseManager = null;
        List<FormResponse> listFormResponse = FormResponseHome.getFormResponseByGuidAndForm( strUserGuid, form.getId( ), true );
        if ( CollectionUtils.isNotEmpty( listFormResponse ) )
        {
            formResponseManager = new FormResponseManager( listFormResponse.get( 0 ) );
            formResponseManager.setIsResponseLoadedFromBackup(true);
        }
        else
        {
            formResponseManager = new FormResponseManager( form );
        }
        return formResponseManager;
    }

    /**
     * Fires a form response event to the asynchronous observers. While the server stops, its executor refuses new tasks:
     * the observers are then notified in the current thread, so that a response saved during the shutdown is still
     * indexed and the request does not fail. The observers read the response again: the event leaves after the commit of the
     * transaction in progress on the pool of the plugin, and is dropped if it is rolled back
     *
     * @param event
     *            the event
     * @param formResponseEvent
     *            the form response event
     */
    static void fireAsync( Event<FormResponseEvent> event, FormResponseEvent formResponseEvent )
    {
        // a workflow task may save or duplicate a response inside the transaction of its action
        TransactionManager.runAfterCommit( FormsPlugin.getPlugin( ), ( ) -> AsyncEvents.fire( event, formResponseEvent ) );
    }

    // FORM RESPONSE CREATION
    /**
     * Fire the create event on given form Response
     * 
     * @param formResponse
     *            the form Response
     */
    public void fireFormResponseEventCreation( FormResponse formResponse )
    {
    	FormResponseEvent formResponseEvent = new FormResponseEvent( formResponse.getId( ) );
        
    	fireAsync( _formResponseEvent.select( FormResponseEvent.class, new TypeQualifier( EventAction.CREATE ) ), formResponseEvent );
    }

    /**
     * Fire the create event on all the form responses associated to given form
     * 
     * @param form
     *            The form
     */
    public void fireFormResponseEventCreation( Form form )
    {
    	List<FormResponse> listFormResponse = FormResponseHome.selectAllFormResponsesUncompleteByIdForm( form.getId( ) );

        for ( FormResponse formResponse : listFormResponse )
        {
            fireFormResponseEventCreation( formResponse );
        }
    }

    // FORM RESPONSE UPDATE
    /**
     * Fire the form response event update on given formResponse
     * 
     * @param formResponse
     *            the formResponse
     */
    public void fireFormResponseEventUpdate( FormResponse formResponse )
    {
        fireFormResponseEventUpdate( formResponse, true );
    }

    /**
     * Fire the form response event update on given formResponse
     *
     * @param formResponse
     *            the formResponse
     * @param updateDateFormResponse
     *            true if the update date of the form response must be updated
     */
    public void fireFormResponseEventUpdate( FormResponse formResponse, boolean updateDateFormResponse )
    {
        FormResponseEvent formResponseEvent = new FormResponseEvent( formResponse.getId( ), updateDateFormResponse );

        fireAsync( _formResponseEvent.select( FormResponseEvent.class, new TypeQualifier( EventAction.UPDATE ) ), formResponseEvent );
    }

    /**
     * Fire the update event on all the form responses associated to given form
     * 
     * @param form
     *            The form
     */
    public void fireFormResponseEventUpdate( Form form )
    {
    	List<FormResponse> listFormResponse = FormResponseHome.selectAllFormResponsesUncompleteByIdForm( form.getId( ) );

        for ( FormResponse formResponse : listFormResponse )
        {
            fireFormResponseEventUpdate( formResponse, false );
        }
    }

    // FORM RESPONSE DELETION

    /**
     * Fire the form response deletion event. It means that the response is removed: the observers also drop what is attached to it (index, assignments)
     * 
     * @param formResponse
     *            the form response
     */
    public void fireFormResponseEventDelete( FormResponse formResponse )
    {
        FormResponseEvent formResponseEvent = new FormResponseEvent( formResponse.getId( ) );
        
    	fireAsync( _formResponseEvent.select( FormResponseEvent.class, new TypeQualifier( EventAction.REMOVE ) ), formResponseEvent );
    }

    /**
     * Fire the delete event of all the form responses associated to given form. Only for responses that are really removed, never to clear an index: see
     * {@link #fireFormResponseEventDelete(FormResponse)}
     * 
     * @param form
     *            the form
     */
    public void fireFormResponseEventDelete( Form form )
    {
    	List<FormResponse> listFormResponse = FormResponseHome.selectAllFormResponsesUncompleteByIdForm( form.getId( ) );

        for ( FormResponse formResponse : listFormResponse )
        {
            fireFormResponseEventDelete( formResponse );
        }
    }
    
    /**
     * Save or update the field of the entry
     * @param entry
     * @param fieldName
     * @param title
     * @param value
     */
    public void saveOrUpdateField( Entry entry, String fieldName, String title, String value )
    {
        if ( entry.getFieldByCode( fieldName ) == null )
        {
            FieldHome.create( GenericAttributesUtils.createOrUpdateField( entry, fieldName, title, value ) );
        }
        else
        {
            FieldHome.update( GenericAttributesUtils.createOrUpdateField( entry, fieldName, title, value ) );
        }
    }

    /**
     * Check if responses exist for a composite (question or group of questions)
     * 
     * @param formDisplay
     *            the form display
     * @return true if responses exist, false otherwise
     */
    public boolean existCompositeResponses( FormDisplay formDisplay )
    {
        boolean existCompositeResponses = false;
        
        if ( CollectionUtils.isEmpty( FormResponseHome.selectAllFormResponsesUncompleteByIdForm( formDisplay.getFormId( ) ) ) )
        {
            return false;
        }
        
        if ( CompositeDisplayType.GROUP.getLabel( ).equalsIgnoreCase( formDisplay.getCompositeType( ) ) )
        {
            List<Question> questionsList = new ArrayList<>( );
            ICompositeDisplay composite = formDisplayToComposite( formDisplay, null, 0 );
            composite.addQuestions( questionsList );
            
            if ( CollectionUtils.isNotEmpty( questionsList ) )
            {
                List<Integer> idEntryList = questionsList.stream( ).map( Question::getIdEntry ).collect( Collectors.toList( ) );
                ResponseFilter responsefilter = new ResponseFilter( );
                responsefilter.setListIdEntry( idEntryList );
                
                existCompositeResponses = existsFilledResponse( responsefilter );
            }
        }
        else if ( CompositeDisplayType.QUESTION.getLabel( ).equalsIgnoreCase( formDisplay.getCompositeType( ) ) )
        {
            Question question = QuestionHome.findByPrimaryKey( formDisplay.getCompositeId( ) );
            
            if ( question != null && question.getIdEntry( ) > 0 )
            {
                ResponseFilter responsefilter = new ResponseFilter( );
                responsefilter.setIdEntry( question.getIdEntry( ) );
                
                existCompositeResponses = existsFilledResponse( responsefilter );
            }
        }
        
        return existCompositeResponses;
    }
    
    /**
     * Check if any response value filled exists for a question
     * 
     * @param responseFilter
     *            the response filter
     * @return true if a response filled exist, false otherwise
     */
    private boolean existsFilledResponse( ResponseFilter responseFilter )
    {
    	boolean existsFilledResponse = false ;
    	
    	List<Response> responseList = ResponseHome.getResponseList( responseFilter );

		if ( CollectionUtils.isNotEmpty( responseList ) 
				&& responseList.stream( ).anyMatch( response -> StringUtils.isNotBlank( response.getResponseValue( ) ) ) )
		{
			existsFilledResponse = true;
		}
    	
    	return existsFilledResponse;
    }

    /**
     * What a save changes in a response kept in the session. When the save is rolled back, the identifiers it gave are free again: the response must not
     * keep them, or the next save could update the row of another response, and the page would look for a file that does not exist any more. The identifiers
     * of the steps and of the answers are not kept here: a save always creates them again.
     * <p>
     * A file store outside the database is not rolled back: the file sent by the failed save stays there, not linked to any response.
     * </p>
     */
    private static final class StateBeforeSave
    {
        private final FormResponse _formResponse;
        private final int _nId;
        private final boolean _bDraft;
        private final Map<FormQuestionResponse, Integer> _mapQuestionResponseIds = new IdentityHashMap<>( );
        private final Map<File, String> _mapFileKeys = new IdentityHashMap<>( );

        /**
         * Constructor
         *
         * @param formResponse
         *            The response, before its save
         */
        StateBeforeSave( FormResponse formResponse )
        {
            _formResponse = formResponse;
            _nId = formResponse.getId( );
            _bDraft = formResponse.isFromSave( );

            for ( FormResponseStep step : ListUtils.emptyIfNull( formResponse.getSteps( ) ) )
            {
                for ( FormQuestionResponse questionResponse : ListUtils.emptyIfNull( step.getQuestions( ) ) )
                {
                    _mapQuestionResponseIds.put( questionResponse, questionResponse.getId( ) );
                    for ( Response response : ListUtils.emptyIfNull( questionResponse.getEntryResponse( ) ) )
                    {
                        if ( response.getFile( ) != null )
                        {
                            _mapFileKeys.put( response.getFile( ), response.getFile( ).getFileKey( ) );
                        }
                    }
                }
            }
        }

        /**
         * Gives its state back to the response, once the save is rolled back
         */
        void restore( )
        {
            _formResponse.setId( _nId );
            _formResponse.setFromSave( _bDraft );
            _mapQuestionResponseIds.forEach( FormQuestionResponse::setId );
            _mapFileKeys.forEach( File::setFileKey );
        }
    }
}
