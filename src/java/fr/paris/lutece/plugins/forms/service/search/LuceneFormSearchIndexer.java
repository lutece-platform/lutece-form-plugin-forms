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
package fr.paris.lutece.plugins.forms.service.search;

import java.util.concurrent.atomic.AtomicInteger;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.Collectors;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.context.BeforeDestroyed;
import jakarta.enterprise.event.Observes;
import jakarta.enterprise.inject.Instance;
import jakarta.inject.Inject;
import jakarta.inject.Named;
import fr.paris.lutece.plugins.forms.exception.LockException;
import fr.paris.lutece.plugins.forms.service.entrytype.EntryTypeNumber;
import fr.paris.lutece.plugins.forms.service.lock.LockResult;
import fr.paris.lutece.plugins.forms.service.lock.LuceneLockManager;
import fr.paris.lutece.plugins.forms.util.NaturalSortKeyBuilder;
import org.apache.commons.lang3.StringUtils;
import org.apache.lucene.document.Document;
import org.apache.lucene.document.Field;
import org.apache.lucene.document.IntPoint;
import org.apache.lucene.document.LongPoint;
import org.apache.lucene.document.NumericDocValuesField;
import org.apache.lucene.document.SortedDocValuesField;
import org.apache.lucene.document.SortedSetDocValuesField;
import org.apache.lucene.document.StoredField;
import org.apache.lucene.document.StringField;
import org.apache.lucene.document.TextField;
import org.apache.lucene.index.DirectoryReader;
import org.apache.lucene.index.IndexWriter;
import org.apache.lucene.search.Query;
import org.apache.lucene.util.BytesRef;

import fr.paris.lutece.plugins.forms.business.Form;
import fr.paris.lutece.plugins.forms.business.FormHome;
import fr.paris.lutece.plugins.forms.business.FormQuestionResponse;
import fr.paris.lutece.plugins.forms.business.FormResponse;
import fr.paris.lutece.plugins.forms.business.FormResponseHome;
import fr.paris.lutece.plugins.forms.business.FormResponseStep;
import fr.paris.lutece.plugins.forms.business.Question;
import fr.paris.lutece.plugins.forms.business.form.search.FormResponseSearchItem;
import fr.paris.lutece.plugins.forms.business.form.search.IndexerAction;
import fr.paris.lutece.plugins.forms.business.form.search.IndexerActionHome;
import fr.paris.lutece.plugins.forms.service.FormsPlugin;
import fr.paris.lutece.plugins.forms.service.entrytype.EntryTypeCheckBox;
import fr.paris.lutece.plugins.forms.service.entrytype.EntryTypeDate;
import fr.paris.lutece.plugins.forms.service.entrytype.EntryTypeNumbering;
import fr.paris.lutece.plugins.forms.service.entrytype.EntryTypeRadioButton;
import fr.paris.lutece.plugins.forms.service.entrytype.EntryTypeSelect;
import fr.paris.lutece.plugins.forms.util.LuceneUtils;
import fr.paris.lutece.plugins.genericattributes.business.Entry;
import fr.paris.lutece.plugins.genericattributes.business.Response;
import fr.paris.lutece.plugins.genericattributes.service.entrytype.EntryTypeServiceManager;
import fr.paris.lutece.plugins.genericattributes.service.entrytype.IEntryTypeService;
import fr.paris.lutece.plugins.workflowcore.business.state.State;
import fr.paris.lutece.plugins.workflowcore.service.state.IStateService;
import fr.paris.lutece.portal.service.daemon.DaemonRunner;
import fr.paris.lutece.portal.service.plugin.Plugin;
import fr.paris.lutece.portal.service.plugin.PluginService;
import fr.paris.lutece.portal.service.search.SearchItem;
import fr.paris.lutece.portal.service.i18n.I18nService;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import fr.paris.lutece.portal.service.util.AppPropertiesService;
import fr.paris.lutece.portal.service.util.RepeatedErrorLog;

/**
 * Forms global indexer
 */
@ApplicationScoped
public class LuceneFormSearchIndexer implements IFormSearchIndexer
{
    private static final Logger LOGGER = LogManager.getLogger( );
    private static final RepeatedErrorLog REPEATED_ERRORS = new RepeatedErrorLog( LOGGER );
    private static final String KEY_RESPONSE = "forms.index.response";
    private static final String KEY_FORM_NOT_FOUND = "forms.index.formNotFound";
    private static final String KEY_FULL_NOT_RUN = "forms.index.fullNotRun";
    private final AtomicInteger _nIndexed = new AtomicInteger( );
    public static final String BEAN_SERVICE = "forms.luceneFormsSearchIndexer";
    private static final String LOG_FULL = "forms.adminFeature.manageSearchIndexation.log.full";
    private static final String LOG_INCREMENTAL = "forms.adminFeature.manageSearchIndexation.log.incremental";
    private static final String LOG_ABORTED_BEFORE_SWAP = "forms.adminFeature.manageSearchIndexation.log.abortedBeforeSwap";
    private static final String LOG_ABORTED_MID_RUN = "forms.adminFeature.manageSearchIndexation.log.abortedMidRun";
    private static final String LOG_ERROR = "forms.adminFeature.manageSearchIndexation.log.error";
    private static final String LOG_ALREADY_RUNNING = "forms.adminFeature.manageSearchIndexation.log.alreadyRunning";
    private static final String LOCKNAME = "forms.lucene.lock";
    private static final int TAILLE_LOT = AppPropertiesService.getPropertyInt( "forms.index.writer.commit.size", 100 );
    private static final boolean CLOSE_WRITER = AppPropertiesService.getPropertyBoolean( "forms.index.writer.multi.apps", true );
    private static final long MS_TIMEOUT_LOCK = AppPropertiesService.getPropertyLong( "forms.index.writer.ms.timeout.lock", 900000L );
    /** Renew the lock well before its TTL expires. A third of the TTL leaves two missed heartbeats of safety margin. */
    private static final long MS_HEARTBEAT_INTERVAL = Math.max( MS_TIMEOUT_LOCK / 3, 10_000L );
    /** Hard ceiling on a single indexing run. Beyond this we abort to free the lock for peers, even if the loop hasn't finished. */
    private static final long MS_MAX_INDEXING_DURATION = AppPropertiesService.getPropertyLong( "forms.index.writer.ms.max.duration", 30L * 60L * 1000L );

    @Inject
    private LuceneFormSearchFactory _luceneFormSearchFactory;
    private IndexWriter _indexWriter;
    @Inject
    private Instance<IStateService> _stateServiceInstance;
    @Inject
    private Instance<ILucenDocumentExternalFieldProvider> _externalFieldProviderInstance;
    private LuceneLockManager _lockManager;

    /**
     * {@link java.text.Collator}, used internally by {@link NaturalSortKeyBuilder}, is not thread-safe. A ThreadLocal
     * gives each indexing thread its own builder instance without re-creating the underlying collators for every
     * document.
     */
    private static final ThreadLocal<NaturalSortKeyBuilder> SORT_KEY_BUILDER = ThreadLocal.withInitial( NaturalSortKeyBuilder::new );

    /**
     * Flip-once flag set either by the heartbeat (lock lost), by the timeout guard (MS_MAX_INDEXING_DURATION
     * exceeded) or by the shutdown observer. Checked at every batch boundary in the indexing loops so a
     * doomed run exits without opening new Lucene writes that could race another instance.
     */
    private final AtomicBoolean _abortCurrentRun = new AtomicBoolean( false );
    private volatile long _runStartTimeMs;
    /** {@code true} between the start and the end of a full or incremental indexing run */
    private volatile boolean _bRunInProgress;

    /**
     * Constructor required by CDI: Weld checks that a normal-scoped bean is proxyable when it re-creates the client proxy of a session read on
     * another cluster member, otherwise WELD-001435 and the session bean of the user is lost. Only used by the proxy, which delegates to the
     * contextual instance.
     */
    protected LuceneFormSearchIndexer( )
    {
    }

    /**
     * Constructor
     *
     * @param lockManager
     *            The LockManager
     */
    @Inject
    public LuceneFormSearchIndexer( @Named( "forms.luceneLockManager" ) LuceneLockManager lockManager )
    {
        _lockManager = lockManager;
    }

    /**
     * Add Indexer Action to perform on a form response
     * 
     * @param nIdFormResponse
     *            the id of the formResponse
     * @param nIdTask
     *            the key of the action to do
     * @param plugin
     *            the plugin
     */
    @Override
    public void addIndexerAction( int nIdFormResponse, int nIdTask, Plugin plugin )
    {
        IndexerAction indexerAction = new IndexerAction( );
        indexerAction.setIdFormResponse( nIdFormResponse );
        indexerAction.setIdTask( nIdTask );
        IndexerActionHome.create( indexerAction, plugin );
    }

    /**
     * {@inheritDoc }
     */
    public String fullIndexing( )
    {

        StringBuilder log = new StringBuilder();
        Plugin plugin = PluginService.getPlugin( FormsPlugin.PLUGIN_NAME );
        _bFullIndexingStillToDo = false;

        try
        {
            LockResult lockResult = _lockManager.acquireLock( LOCKNAME, MS_TIMEOUT_LOCK );
            log.append( localize( LOG_FULL ) );
            REPEATED_ERRORS.end( KEY_FULL_NOT_RUN );

            beginRun( );
            ScheduledExecutorService heartbeat = startLockHeartbeat( lockResult );
            try
            {
                initIndexing( true );

                if ( _indexWriter == null )
                {
                    // Already logged with its cause by the factory. The actions waiting for the next indexing are kept.
                    log.append( "; " ).append( localize( LOG_ERROR ) );
                    return log.toString( );
                }

                // read before the responses : a change made since then has its own action, that stays for the next incremental indexing
                List<IndexerAction> listActions = getAllIndexerAction( plugin );
                List<Integer> listFormResponsesId = FormResponseHome.selectAllFormResponsesId( );
                LogManager.getLogger( DaemonRunner.LOGGER_PREFIX + FormsSearchIndexerDaemon.DAEMON_ID ).info( "Full indexing started: {} form response(s)",
                        listFormResponsesId.size( ) );

                deleteIndex();
                Set<Integer> setFailed = indexFormResponseList( listFormResponsesId, plugin );

                if ( shouldAbort( ) )
                {
                    log.append( "; " ).append( localize( LOG_ABORTED_BEFORE_SWAP, abortReason( ) ) );
                    // too long: it would be too long at each run
                    _bFullIndexingStillToDo = !_bMaxDurationExceeded;
                    if ( _bMaxDurationExceeded )
                    {
                        LOGGER.error( "The full indexing of the form responses was stopped because it is too long: the former index is kept, a full indexing is to be requested again" );
                    }
                }
                else
                {
                    _luceneFormSearchFactory.swapIndex();
                    // only now : without the new index, the old one still needs them
                    listActions.removeIf( action -> setFailed.contains( action.getIdFormResponse( ) ) );
                    removeListIndexerAction( listActions, plugin );
                }
            }
            catch (Exception e)
            {
                LOGGER.error( "The full indexing of the form responses failed: a full indexing is to be requested again", e );
                log.append( "; " ).append( localize( LOG_ERROR ) );
            }
            finally
            {
                stopLockHeartbeat( heartbeat );
                closeIndexing();
                endRun( );
                _lockManager.releaseLock( lockResult );
            }

        }
        catch (LockException e) {
            log.append( localize( LOG_ALREADY_RUNNING ) );
            _bFullIndexingStillToDo = true;
            REPEATED_ERRORS.warnWithoutException( KEY_FULL_NOT_RUN,
                    "Full indexing of the form responses requested but not run: another indexing holds the lock, the request is kept for the next run" );
        }

        return log.toString();
    }

    /**
     * {@inheritDoc }
     */
    public String incrementalIndexing() {

        StringBuilder log = new StringBuilder();

        try {
            LockResult lockResult = _lockManager.acquireLock(LOCKNAME, MS_TIMEOUT_LOCK);

            log.append( localize( LOG_INCREMENTAL ) );
            beginRun( );
            ScheduledExecutorService heartbeat = startLockHeartbeat( lockResult );
            try {
                initIndexing( false );

                if ( _indexWriter == null )
                {
                    // Already logged with its cause by the factory
                    log.append( "; " ).append( localize( LOG_ERROR ) );
                    return log.toString( );
                }

                processIndexing();
                if ( shouldAbort( ) )
                {
                    log.append( "; " ).append( localize( LOG_ABORTED_MID_RUN, abortReason( ) ) );
                }
            } catch (Exception e) {
                LOGGER.error( "The indexing of the form responses failed", e );
                log.append( "; " ).append( localize( LOG_ERROR ) );
            } finally {
                stopLockHeartbeat( heartbeat );
                closeIndexing();
                endRun( );
                _lockManager.releaseLock(lockResult);
            }

        } catch (LockException e) {
            log.append( localize( LOG_ALREADY_RUNNING ) );
        }

        return log.toString();
    }

    /**
     * Start a background heartbeat that renews the distributed indexing lock at
     * {@link #MS_HEARTBEAT_INTERVAL}, so an indexing run that outlives the initial
     * {@link #MS_TIMEOUT_LOCK} TTL is still protected from another node reclaiming
     * the lock mid-write. On refresh failure the flag {@link #_abortCurrentRun} is
     * set so the indexing loop exits at the next batch boundary: continuing would
     * risk a double-writer scenario because another instance can acquire the lock
     * as soon as the DAO reports the row reclaimed.
     */
    private ScheduledExecutorService startLockHeartbeat( final LockResult lockResult )
    {
        ScheduledExecutorService executor = Executors.newSingleThreadScheduledExecutor( runnable -> {
            Thread thread = new Thread( runnable, "forms-lucene-lock-heartbeat" );
            thread.setDaemon( true );
            return thread;
        } );
        executor.scheduleAtFixedRate( ( ) -> {
            try
            {
                _lockManager.refreshLock( lockResult, MS_TIMEOUT_LOCK );
            }
            catch ( Exception e )
            {
                signalAbort( "lock refresh failed: " + e.getClass( ).getSimpleName( ) );
            }
        }, MS_HEARTBEAT_INTERVAL, MS_HEARTBEAT_INTERVAL, TimeUnit.MILLISECONDS );
        return executor;
    }

    /**
     * Stops renewing the indexing lock
     *
     * @param executor the executor that renews it, null if it was not started
     */
    private void stopLockHeartbeat( ScheduledExecutorService executor )
    {
        if ( executor != null )
        {
            executor.shutdownNow( );
        }
    }

    /** why the current run is stopped, null when it is not */
    private volatile String _abortReason;

    /** true when the current run is stopped because of its duration */
    private volatile boolean _bMaxDurationExceeded;

    /** true when the last full indexing did not run, see {@link #isFullIndexingStillToDo()} */
    private volatile boolean _bFullIndexingStillToDo;

    /** the form responses not indexed since the last call of {@link #takeFailedResponses()} */
    private final Set<Integer> _setFailedResponses = ConcurrentHashMap.newKeySet( );

    /** Marks the start of a run: forgets the stop asked for the former one and starts its maximum duration */
    private void beginRun( )
    {
        _abortCurrentRun.set( false );
        _abortReason = null;
        _bMaxDurationExceeded = false;
        _runStartTimeMs = System.currentTimeMillis( );
        _bRunInProgress = true;
    }

    /** Marks the end of a run */
    private void endRun( )
    {
        _bRunInProgress = false;
    }

    /**
     * @return {@code true} while a full or incremental indexing run is in progress
     */
    boolean isRunInProgress( )
    {
        return _bRunInProgress;
    }

    /**
     * @return {@code true} if the current run must stop as soon as possible: lock lost,
     *         run exceeded {@link #MS_MAX_INDEXING_DURATION}, or shutdown requested.
     */
    private boolean shouldAbort( )
    {
        if ( _abortCurrentRun.get( ) )
        {
            return true;
        }
        if ( _runStartTimeMs > 0L && System.currentTimeMillis( ) - _runStartTimeMs > MS_MAX_INDEXING_DURATION )
        {
            _bMaxDurationExceeded = true;
            signalAbort( "exceeded max indexing duration of " + MS_MAX_INDEXING_DURATION + "ms" );
            return true;
        }
        return false;
    }

    /**
     * Raises the abort flag of the current run for an error
     *
     * @param reason the reason, shown in the log and on the indexing screen
     */
    private void signalAbort( String reason )
    {
        signalAbort( reason, true );
    }

    /**
     * Raises the abort flag of the current run
     *
     * @param reason
     *            the reason, shown in the log and on the indexing screen
     * @param bError
     *            {@code true} to log at ERROR (lock lost, maximum duration exceeded), {@code false} to log at WARN (a stop of the application: a new indexing is needed)
     */
    private void signalAbort( String reason, boolean bError )
    {
        if ( _abortCurrentRun.compareAndSet( false, true ) )
        {
            _abortReason = reason;
            String strMessage = "[forms] indexing aborted: {} — partial writes will be dropped to keep the shared index consistent";
            if ( bError )
            {
                LOGGER.error( strMessage, reason );
            }
            else
            {
                LOGGER.warn( strMessage, reason );
            }
        }
    }

    /**
     * Localize a line of the run log, shown on the indexing screen: the daemon has no request, the default locale of the site is used
     *
     * @param strKey
     *            the i18n key
     * @param args
     *            the arguments of the message
     * @return the localized line
     */
    private static String localize( String strKey, Object... args )
    {
        // Without argument the message is not a MessageFormat pattern: its apostrophes are kept as they are
        return ( args.length == 0 ) ? I18nService.getLocalizedString( strKey, I18nService.getDefaultLocale( ) )
                : I18nService.getLocalizedString( strKey, args, I18nService.getDefaultLocale( ) );
    }

    /** @return why the current run is stopped, for the messages */
    private String abortReason( )
    {
        return _abortReason != null ? _abortReason : "unknown";
    }

    /**
     * Event observer that fires before any {@code @ApplicationScoped} bean is destroyed. We use it
     * rather than {@code @PreDestroy} to guarantee ordering: the abort flag is raised while the
     * indexing thread (and the lock manager) are still alive, so the loop can exit cleanly and
     * {@link #_lockManager} can still be called to release the lock.
     */
    void onBeforeShutdown( @Observes @BeforeDestroyed( ApplicationScoped.class ) Object event )
    {
        // A stop is a normal event: nothing to abort and nothing to log when no indexing runs (LUT-36320)
        if ( _bRunInProgress )
        {
            signalAbort( "application shutdown", false );
        }
    }

    /**
     * {@inheritDoc }
     */
    @Override
    public void indexDocument( int nIdFormResponse, int nIdTask, Plugin plugin )
    {
        addIndexerAction( nIdFormResponse, nIdTask, plugin );
    }

    /**
     * Index all the idFormResponses
     *
     * @param listFormResponsesId list id of form responses
     * @param plugin The plugin
     * @return the ids of the form responses that could not be indexed
     */
    private Set<Integer> indexFormResponseList( List<Integer> listFormResponsesId, Plugin plugin )
    {
        Set<Integer> setFailed = new HashSet<>( );
        List<FormResponse> listFormResponses = new ArrayList<>(TAILLE_LOT);
        for (Integer nIdFormResponse : listFormResponsesId) {
            if ( shouldAbort( ) )
            {
                return setFailed;
            }
            FormResponse response = FormResponseHome.findByPrimaryKeyForIndex(nIdFormResponse);
            if (response != null)
            {
                listFormResponses.add(response);
            }
            if (listFormResponses.size() == TAILLE_LOT)
            {
                setFailed.addAll( indexFormResponseList( listFormResponses, null, false, plugin ) );
                listFormResponses.clear();
            }
        }
        if ( shouldAbort( ) )
        {
            return setFailed;
        }
        setFailed.addAll( indexFormResponseList( listFormResponses, null, false, plugin ) );
        return setFailed;
    }

    /**
     * Remove IndexerAction that have no use
     *
     * @param listActionAdd list of inderAction Add
     * @param listActionUpdate list of inderAction Update
     * @param listActionDelete list of inderAction Delete
     * @param plugin the plugin
     */
    private void removeConcurrentAction( List<IndexerAction> listActionAdd, List<IndexerAction> listActionUpdate, List<IndexerAction> listActionDelete, Plugin plugin)
    {
        List<IndexerAction> listActionToRemove = new ArrayList<>();

        Set<Integer> listIdsToAdd = listActionAdd.stream().map( IndexerAction::getIdFormResponse ).collect( Collectors.toSet() );
        Set<Integer> listIdsToDelete = listActionDelete.stream().map( IndexerAction::getIdFormResponse ).collect( Collectors.toSet() );

        List<Integer> duplicateIdForm = new ArrayList<>();
        for ( IndexerAction action : listActionDelete )
        {
            // No need to remove document
            if ( listIdsToAdd.contains( action.getIdFormResponse() ) || duplicateIdForm.contains( action.getIdFormResponse() ) )
            {
                listActionToRemove.add( action );
            }
            else
            {
                duplicateIdForm.add( action.getIdFormResponse() );
            }
        }

        duplicateIdForm.clear();
        for ( IndexerAction action : listActionUpdate )
        {
            // No need to update indexe, The document going to be created with last version
            if ( listIdsToAdd.contains( action.getIdFormResponse() ) || duplicateIdForm.contains( action.getIdFormResponse() ) )
            {
                listActionToRemove.add( action );
            }
            else
            {
                duplicateIdForm.add(action.getIdFormResponse());
            }
        }

        duplicateIdForm.clear();
        for ( IndexerAction action : listActionAdd )
        {
            // No need to insert indexe
            if ( listIdsToDelete.contains( action.getIdFormResponse() ) || duplicateIdForm.contains( action.getIdFormResponse() ) )
            {
                listActionToRemove.add( action );
            }
            else
            {
                duplicateIdForm.add(action.getIdFormResponse());
            }
        }

        listActionAdd.removeAll( listActionToRemove.stream().filter( a -> a.getIdTask() == IndexerAction.TASK_CREATE ).collect( Collectors.toSet() ) );
        listActionDelete.removeAll( listActionToRemove.stream().filter( a -> a.getIdTask() == IndexerAction.TASK_DELETE ).collect( Collectors.toSet() ) );
        listActionUpdate.removeAll( listActionToRemove.stream().filter( a -> a.getIdTask() == IndexerAction.TASK_MODIFY ).collect( Collectors.toSet() ) );

        removeListIndexerAction( listActionToRemove, plugin );
    }

    /**
     * process the incremental indexing
     */
    public synchronized void processIndexing( )
    {

        Plugin plugin = PluginService.getPlugin( FormsPlugin.PLUGIN_NAME );

        List<IndexerAction> listActionAdd = new ArrayList<>();
        List<IndexerAction> listActionUpdate = new ArrayList<>();
        List<IndexerAction> listActionDelete = new ArrayList<>();

        for ( IndexerAction action : getAllIndexerAction( plugin ) )
        {
            switch ( action.getIdTask() )
            {
                case IndexerAction.TASK_DELETE :
                    listActionDelete.add( action );
                    break;

                case IndexerAction.TASK_CREATE :
                    listActionAdd.add( action );
                    break;

                case IndexerAction.TASK_MODIFY :
                    listActionUpdate.add( action );
                    break;

                default:
                    throw new IllegalStateException("Unexpected value: " + action.getIdTask());
            }
        }

        removeConcurrentAction(listActionAdd, listActionUpdate, listActionDelete, plugin);

        // Document to remove
        deleteDocument( listActionDelete, plugin);

        List<IndexerAction> listComputingAction = new ArrayList<>();

        // Create document: written as an update (the documents of the response are replaced), so a response already indexed by a full
        // indexing run, or whose creation was queued twice, is never indexed twice
        List<FormResponse> listFormResponses = new ArrayList<>( TAILLE_LOT );
        for ( IndexerAction actionAdd : listActionAdd )
        {
            if ( shouldAbort( ) )
            {
                return;
            }
            FormResponse response = FormResponseHome.findByPrimaryKeyForIndex( actionAdd.getIdFormResponse() );
            listComputingAction.add( actionAdd );
            if ( response != null )
            {
                listFormResponses.add( response );
            }
            if ( listFormResponses.size( ) == TAILLE_LOT )
            {
                indexFormResponseList( listFormResponses, listComputingAction, true, plugin );
                listFormResponses.clear( );
                listComputingAction.clear();
            }
        }
        if ( shouldAbort( ) )
        {
            return;
        }
        indexFormResponseList( listFormResponses, listComputingAction, true, plugin );
        listComputingAction.clear();

        //Update document
        listFormResponses.clear();
        for ( IndexerAction actionUpdate : listActionUpdate )
        {
            if ( shouldAbort( ) )
            {
                return;
            }
            FormResponse response = FormResponseHome.findByPrimaryKeyForIndex( actionUpdate.getIdFormResponse() );
            listComputingAction.add( actionUpdate );
            if ( response != null )
            {
                listFormResponses.add( response );
            }
            if ( listFormResponses.size( ) == TAILLE_LOT )
            {
                indexFormResponseList( listFormResponses, listComputingAction, true, plugin );
                listFormResponses.clear( );
                listComputingAction.clear();
            }
        }
        if ( shouldAbort( ) )
        {
            return;
        }
        indexFormResponseList( listFormResponses, listComputingAction, true, plugin );
        listComputingAction.clear();

    }

    /**
     * {@inheritDoc}
     */
    public int takeIndexedCount( )
    {
        return _nIndexed.getAndSet( 0 );
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<Integer> takeFailedResponses( )
    {
        List<Integer> listFailed = _setFailedResponses.stream( ).sorted( ).collect( Collectors.toList( ) );
        _setFailedResponses.removeAll( listFailed );
        return listFailed;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean isFullIndexingStillToDo( )
    {
        return _bFullIndexingStillToDo;
    }

    /**
     * {@inheritDoc}
     */
    public boolean isIndexerInitialized( )
    {
        try
        {
            return DirectoryReader.indexExists( _luceneFormSearchFactory.getDirectory( ) );
        }
        catch( Exception e )
        {
            LOGGER.error( "Indexing error ", e );
        }
        return false;
    }

    /**
     * Index a batch of form responses. A response whose document cannot be built keeps its action and its former document: it is tried again by the next
     * incremental indexing
     *
     * @param listFormResponse the form responses
     * @param listComputingAction the actions of the batch, null for a full indexing
     * @param update true to replace the documents of the responses
     * @param plugin the plugin
     * @return the ids of the form responses that could not be indexed
     */
    private Set<Integer> indexFormResponseList( List<FormResponse> listFormResponse, List<IndexerAction> listComputingAction, boolean update, Plugin plugin )
    {
        Set<Integer> setFailed = new HashSet<>( );

        Map<Integer, Form> mapForms = FormHome.getFormList( ).stream( ).collect( Collectors.toMap( Form::getId, form -> form ) );
        List<Document> documentList = new ArrayList<>( );
        try
        {
            for ( FormResponse formResponse : listFormResponse )
            {
                Document doc = null;
                Form form = mapForms.get( formResponse.getFormId( ) );
                if ( form == null )
                {
                    REPEATED_ERRORS.warnWithoutException( KEY_FORM_NOT_FOUND, "The form response " + formResponse.getId( ) + " is not in the index: its form "
                            + formResponse.getFormId( ) + " no longer exists" );
                    continue;
                }

                State formResponseState = null;
                if ( !_stateServiceInstance.isUnsatisfied( ) )
                {
                    formResponseState = _stateServiceInstance.get( ).findByResource( formResponse.getId( ), FormResponse.RESOURCE_TYPE, form.getIdWorkflow( ) );
                }
                else
                {
                    formResponseState = new State( );
                    formResponseState.setId( -1 );
                    formResponseState.setName( StringUtils.EMPTY );
                }

                try
                {
                    doc = getDocument( formResponse, form, formResponseState );
                }
                catch( Exception e )
                {
                    setFailed.add( formResponse.getId( ) );
                    _setFailedResponses.add( formResponse.getId( ) );
                    REPEATED_ERRORS.error( KEY_RESPONSE, "The form response " + formResponse.getId( ) + " cannot be indexed", e );
                }

                if ( doc != null )
                {
                    documentList.add( doc );
                }
            }
        }
        finally
        {
            // The builder is reused within a batch, never kept on the pooled thread after it
            SORT_KEY_BUILDER.remove( );
        }

        if( update )
        {
            List<IndexerAction> listDone = listComputingAction.stream( ).filter( action -> !setFailed.contains( action.getIdFormResponse( ) ) )
                    .collect( Collectors.toList( ) );
            updateDocuments( documentList, listDone, plugin );
        }
        else
        {
            addDocuments( documentList );
        }
        return setFailed;
    }

    /**
     * update the list of document in the writer and remove the list of action in the database
     *
     * @param documentList the documentList
     * @param listComputingAction the list of action
     * @param plugin the plugin
     */
    private void updateDocuments( List<Document> documentList, List<IndexerAction> listComputingAction, Plugin plugin)
    {
        if ( documentList.isEmpty() )
        {
            removeListIndexerAction( listComputingAction, plugin );
            return;
        }

        provideExternalFields( documentList );
        try
        {

            List<Query> luceneQueryList = new ArrayList<>( );
            for (IndexerAction action : listComputingAction)
            {
                luceneQueryList.add(IntPoint.newExactQuery( FormResponseSearchItem.FIELD_ID_FORM_RESPONSE, action.getIdFormResponse() ));
            }

            _indexWriter.deleteDocuments( luceneQueryList.toArray(new Query[luceneQueryList.size()]) );
            _indexWriter.addDocuments( documentList);
            _indexWriter.commit();
            _nIndexed.addAndGet( documentList.size( ) );
            _luceneFormSearchFactory.refreshSearcher( );
            removeListIndexerAction( listComputingAction , plugin );
        }
        catch( IOException e )
        {
            listComputingAction.forEach( action -> _setFailedResponses.add( action.getIdFormResponse( ) ) );
            LOGGER.error( "{} form response(s) not indexed: the index cannot be written, their changes stay in the queue for the next run", documentList.size( ), e );
        }
        documentList.clear( );
    }

    /**
     * Add the documents of a full indexing in the writer
     *
     * @param documentList the documentList
     * @throws UncheckedIOException if they cannot be written: the new index would be incomplete, it must not replace the former one
     */
    private void addDocuments( List<Document> documentList )
    {
        if ( documentList.isEmpty( ) )
        {
            return;
        }

        provideExternalFields( documentList );
        try
        {
            _indexWriter.addDocuments( documentList );
            _indexWriter.commit( );
            _nIndexed.addAndGet( documentList.size( ) );
            _luceneFormSearchFactory.refreshSearcher( );
        }
        catch( IOException e )
        {
            throw new UncheckedIOException( "The documents of the form responses cannot be written", e );
        }
    }

    /**
     * Provide external fields to Document objects
     * 
     * @param documentList
     *            list of Document objects
     *
     */
    private void provideExternalFields( List<Document> documentList )
    {
    	if ( !_externalFieldProviderInstance.isUnsatisfied( ) )
    	{
    		_externalFieldProviderInstance.stream( ).forEach( provider -> provider.provideFields( documentList ) );
    	}
    }


    /**
     * Init the indexing action
     *
     * @param fullIndexing
     *              The boolean which tell if the indexing are for full or incremental
     */
    private void initIndexing( boolean fullIndexing )
    {
        if (fullIndexing)
        {
            _indexWriter = _luceneFormSearchFactory.getIndexWriter( true, false );
        }
        else
        {
            _indexWriter = _luceneFormSearchFactory.getIndexWriter( false, true );
        }
    }

    /**
     * close the indexing action
     */
    private void closeIndexing( )
    {
        if ( _indexWriter != null && _indexWriter.isOpen() && CLOSE_WRITER ) {
            try {
                _indexWriter.close();
            } catch (IOException e) {
                LOGGER.error("Unable to close index writer ", e);
            }
        }

    }

    /**
     * Empties the new index of a full indexing
     *
     * @throws UncheckedIOException if it cannot be emptied: it would hold documents of a former indexing, it must not replace the current index
     */
    private void deleteIndex( )
    {
        try
        {
            _indexWriter.deleteAll( );
        }
        catch( IOException e )
        {
            throw new UncheckedIOException( "The new index of the form responses cannot be emptied", e );
        }
    }

    /**
     * cut listActionDelete in TAILLE_LOT, and call deleteDocumentBlock
     * @param listActionDelete
     * @param plugin
     */
    private void deleteDocument( List<IndexerAction> listActionDelete, Plugin plugin )
    {

        List<IndexerAction> listActionToCompute;

        while ( !listActionDelete.isEmpty() ) {
            if (listActionDelete.size() >= TAILLE_LOT) {
                listActionToCompute = listActionDelete.subList(0, TAILLE_LOT);
            } else {
                listActionToCompute = listActionDelete.subList(0, listActionDelete.size() );
            }

            deleteDocumentBlock( listActionToCompute , plugin );

            listActionToCompute.clear();
        }
    }

    /**
     * remove document in indexe, and remove the action after
     * @param listActionDelete the listActionDelete
     * @param plugin the plugin
     */
    private void deleteDocumentBlock( List<IndexerAction> listActionDelete, Plugin plugin )
    {
        try
        {
            Query[] queryList = new Query [listActionDelete.size( )];
            for ( int i = 0; i < listActionDelete.size( ) ; i++)
            {
                queryList[i] = IntPoint.newExactQuery( FormResponseSearchItem.FIELD_ID_FORM_RESPONSE, listActionDelete.get(i).getIdFormResponse() );
            }

            _indexWriter.deleteDocuments( queryList );
            _indexWriter.commit();
            _luceneFormSearchFactory.refreshSearcher( );
            removeListIndexerAction( listActionDelete , plugin );
        }
        catch( IOException e )
        {
            LOGGER.error( "{} form response(s) not removed from the index: it cannot be written, their removal stays in the queue for the next run", listActionDelete.size( ), e );
        }
    }

    /**
     * Remove a list of indexer Action
     *
     * @param listAction
     *            the list of the action to remove
     * @param plugin
     *            the plugin
     */
    private void removeListIndexerAction( List<IndexerAction> listAction, Plugin plugin )
    {
        IndexerActionHome.remove( listAction.stream( ).map( IndexerAction::getIdAction ).distinct( ).collect( Collectors.toList( ) ), plugin );
    }

    /**
     * return a list of IndexerAction
     *
     * @param plugin
     *            the plugin
     * @return a list of IndexerAction
     */
    private List<IndexerAction> getAllIndexerAction( Plugin plugin )
    {
        return IndexerActionHome.getList( plugin );
    }

    /**
     * Builds a document which will be used by Lucene during the indexing of this record
     * 
     * @param formResponse
     *            the formResponse object
     * @param form
     *            the form
     * @return a lucene document filled with the record data
     */
    private Document getDocument( FormResponse formResponse, Form form, State formResponseState )
    {
        // make a new, empty document
        Document doc = new Document( );

        int nIdFormResponse = formResponse.getId( );

        // --- document identifier
        doc.add( new StringField( SearchItem.FIELD_UID, String.valueOf( nIdFormResponse ), Field.Store.YES ) );

        // --- form response identifier
        doc.add( new IntPoint( FormResponseSearchItem.FIELD_ID_FORM_RESPONSE, nIdFormResponse ) );
        doc.add( new NumericDocValuesField( FormResponseSearchItem.FIELD_ID_FORM_RESPONSE, nIdFormResponse ) );
        doc.add( new StoredField( FormResponseSearchItem.FIELD_ID_FORM_RESPONSE, nIdFormResponse ) );

        // --- field contents
        doc.add( new TextField( SearchItem.FIELD_CONTENTS, manageNullValue( getContentToIndex( formResponse ) ), Field.Store.NO ) );

        // --- form title
        String strFormTitle = indexableTerm( manageNullValue( form.getTitle( ) ) );
        doc.add( new StringField( FormResponseSearchItem.FIELD_FORM_TITLE, strFormTitle, Field.Store.YES ) );
        doc.add( new SortedDocValuesField( FormResponseSearchItem.FIELD_FORM_TITLE, new BytesRef( strFormTitle ) ) );

        // --- id form
        doc.add( new IntPoint( FormResponseSearchItem.FIELD_ID_FORM, form.getId( ) ) );
        doc.add( new NumericDocValuesField( FormResponseSearchItem.FIELD_ID_FORM, form.getId( ) ) );
        doc.add( new StoredField( FormResponseSearchItem.FIELD_ID_FORM, form.getId( ) ) );

        // --- form response date create
        Long longCreationDate = formResponse.getCreation( ).getTime( );
        doc.add( new LongPoint( FormResponseSearchItem.FIELD_DATE_CREATION, longCreationDate ) );
        doc.add( new NumericDocValuesField( FormResponseSearchItem.FIELD_DATE_CREATION, longCreationDate ) );
        doc.add( new StoredField( FormResponseSearchItem.FIELD_DATE_CREATION, longCreationDate ) );

        // --- form response date closure
        Long longUpdateDate = formResponse.getUpdate( ).getTime( );
        doc.add( new LongPoint( FormResponseSearchItem.FIELD_DATE_UPDATE, longUpdateDate ) );
        doc.add( new NumericDocValuesField( FormResponseSearchItem.FIELD_DATE_UPDATE, longUpdateDate ) );
        doc.add( new StoredField( FormResponseSearchItem.FIELD_DATE_UPDATE, longUpdateDate ) );

        if ( formResponseState != null )
        {
            // --- id form response workflow state
            int nIdFormResponseWorkflowState = formResponseState.getId( );
            doc.add( new IntPoint( FormResponseSearchItem.FIELD_ID_WORKFLOW_STATE, nIdFormResponseWorkflowState ) );
            doc.add( new NumericDocValuesField( FormResponseSearchItem.FIELD_ID_WORKFLOW_STATE, nIdFormResponseWorkflowState ) );
            doc.add( new StoredField( FormResponseSearchItem.FIELD_ID_WORKFLOW_STATE, nIdFormResponseWorkflowState ) );

            // --- form response workflow state title
            String strFormResponseWorkflowStateTitle = indexableTerm( manageNullValue( formResponseState.getName( ) ) );
            doc.add( new StringField( FormResponseSearchItem.FIELD_TITLE_WORKFLOW_STATE, strFormResponseWorkflowStateTitle, Field.Store.YES ) );
            doc.add( new SortedDocValuesField( FormResponseSearchItem.FIELD_TITLE_WORKFLOW_STATE, new BytesRef( strFormResponseWorkflowStateTitle ) ) );
        }

        // --- form response entry code / fields
        Set<String> setFieldNameBuilderUsed = new HashSet<>( );
        for ( FormResponseStep formResponseStep : formResponse.getSteps( ) )
        {
            for ( FormQuestionResponse formQuestionResponse : formResponseStep.getQuestions( ) )
            {
                String strQuestionCode = formQuestionResponse.getQuestion( ).getCode( );
                Entry entry = formQuestionResponse.getQuestion( ).getEntry( );
                IEntryTypeService entryTypeService = EntryTypeServiceManager.getEntryTypeService( entry );

                for ( Response response : formQuestionResponse.getEntryResponse( ) )
                {
                    fr.paris.lutece.plugins.genericattributes.business.Field responseField = response.getField( );

                    if ( !StringUtils.isEmpty( response.getResponseValue( ) ) )
                    {
                        StringBuilder fieldNameBuilder = new StringBuilder(
                                LuceneUtils.createLuceneEntryKey( strQuestionCode, response.getIterationNumber( ) ) );

                        if ( responseField != null )
                        {
                            String getFieldName = getFieldName( responseField, response );
                            fieldNameBuilder.append( FormResponseSearchItem.FIELD_RESPONSE_FIELD_SEPARATOR );
                            fieldNameBuilder.append( getFieldName );
                        }

                        if ( !setFieldNameBuilderUsed.contains( fieldNameBuilder.toString( ) ) )
                        {
                            setFieldNameBuilderUsed.add( fieldNameBuilder.toString( ) );
                            if ( entryTypeService instanceof EntryTypeDate )
                            {
                                try
                                {
                                    Long timestamp = Long.valueOf( response.getResponseValue( ) );
                                    doc.add( new LongPoint( fieldNameBuilder.toString( ) + FormResponseSearchItem.FIELD_DATE_SUFFIX, timestamp ) );
                                    doc.add( new NumericDocValuesField( fieldNameBuilder.toString( ) + FormResponseSearchItem.FIELD_DATE_SUFFIX, timestamp ) );
                                    doc.add( new StoredField( fieldNameBuilder.toString( ) + FormResponseSearchItem.FIELD_DATE_SUFFIX, timestamp ) );
                                }
                                catch( Exception e )
                                {
                                    // without the value nor the exception, whose message holds it: it is the answer of a user
                                    REPEATED_ERRORS.warnWithoutException( "date." + strQuestionCode, "The answer " + response.getIdResponse( ) + " of the form response "
                                            + formResponse.getId( ) + " (question " + strQuestionCode + ") is not a date, it is not indexed as a date" );
                                }
                            }
                            else
                                if ( entryTypeService instanceof EntryTypeNumbering || entryTypeService instanceof EntryTypeNumber )
                                {
                                    try
                                    {
                                        Integer value = Integer.valueOf( response.getResponseValue( ) );
                                        doc.add( new IntPoint( fieldNameBuilder.toString( ) + FormResponseSearchItem.FIELD_INT_SUFFIX, value ) );
                                        doc.add( new NumericDocValuesField( fieldNameBuilder.toString( ) + FormResponseSearchItem.FIELD_INT_SUFFIX, value ) );
                                        doc.add( new StoredField( fieldNameBuilder.toString( ) + FormResponseSearchItem.FIELD_INT_SUFFIX, value ) );
                                    }
                                    catch( NumberFormatException e )
                                    {
                                        REPEATED_ERRORS.warnWithoutException( "number." + strQuestionCode, "The answer " + response.getIdResponse( ) + " of the form response "
                                                + formResponse.getId( ) + " (question " + strQuestionCode + ") is not an integer, it is not indexed as a number" );
                                    }
                                }
                                else
                                    if ( entryTypeService instanceof EntryTypeSelect || entryTypeService instanceof EntryTypeRadioButton || entryTypeService instanceof EntryTypeCheckBox )
                                    {
                                        doc.add( new StringField( fieldNameBuilder.toString( ) + FormResponseSearchItem.FIELD_SELECT_SUFFIX, indexableTerm( response.getResponseValue( ) ), Field.Store.YES ) );

                                        String sortIndexList = LuceneUtils.createLuceneEntryKey( strQuestionCode, response.getIterationNumber( ) );

                                        doc.add( new SortedSetDocValuesField( sortIndexList,
                                                new BytesRef( SORT_KEY_BUILDER.get( ).build( response.getResponseValue( ) ) ) ) );
                                        if ( responseField != null && StringUtils.isNotEmpty( responseField.getTitle( ) ) )
                                        {
                                            doc.add( new StringField( fieldNameBuilder.toString( ) + FormResponseSearchItem.FIELD_SELECT_TITLE , indexableTerm( responseField.getTitle( ) ), Field.Store.YES ) );
                                        }
                                    }
                                else
                                {
                                    // a value is not bounded by every entry type: a term longer than Lucene accepts would make the whole batch fail
                                    doc.add( new StringField( fieldNameBuilder.toString( ), indexableTerm( response.getResponseValue( ) ), Field.Store.YES ) );

                                    doc.add( new SortedSetDocValuesField( fieldNameBuilder.toString( ),
                                            new BytesRef( SORT_KEY_BUILDER.get( ).build( response.getResponseValue( ) ) ) ) );
                                }

                        }
                        else
                        {
                            // normal for a question with several answers, such as several files
                            LOGGER.debug( "Form response {}, question {}: several answers for the same field of the index, only the first one is indexed",
                                    formResponse.getId( ), strQuestionCode );

                        }

                    }
                }
            }
        }

        addEmptyIterations( doc, formResponse, setFieldNameBuilderUsed );

        return doc;
    }

    /**
     * Adds a stored field with an empty value for a question of a repeatable group left empty in an iteration. The values of a question
     * are listed by iteration in the multiview cells: without it, an empty iteration left no trace, and the n-th value of two columns of the
     * same group no longer belonged to the same iteration. The field is stored only (not indexed, no doc values): searches, filters and
     * sorts are unchanged. A question that has a single iteration in the response gets nothing.
     *
     * @param doc
     *            the Lucene document of the response
     * @param formResponse
     *            the form response
     * @param setFieldNameUsed
     *            the names of the fields already written in the document
     */
    static void addEmptyIterations( Document doc, FormResponse formResponse, Set<String> setFieldNameUsed )
    {
        Map<String, Set<Integer>> mapIterationsByCode = new HashMap<>( );
        Map<String, Set<Integer>> mapEmptyIterationsByCode = new HashMap<>( );

        for ( FormResponseStep formResponseStep : formResponse.getSteps( ) )
        {
            for ( FormQuestionResponse formQuestionResponse : formResponseStep.getQuestions( ) )
            {
                Question question = formQuestionResponse.getQuestion( );
                if ( question == null || StringUtils.isEmpty( question.getCode( ) ) )
                {
                    continue;
                }
                int nIteration = Math.max( question.getIterationNumber( ), 0 );
                mapIterationsByCode.computeIfAbsent( question.getCode( ), k -> new HashSet<>( ) ).add( nIteration );

                boolean bEmpty = formQuestionResponse.getEntryResponse( ) == null
                        || formQuestionResponse.getEntryResponse( ).stream( ).allMatch( r -> StringUtils.isEmpty( r.getResponseValue( ) ) );
                if ( bEmpty )
                {
                    mapEmptyIterationsByCode.computeIfAbsent( question.getCode( ), k -> new HashSet<>( ) ).add( nIteration );
                }
            }
        }

        for ( Map.Entry<String, Set<Integer>> entry : mapEmptyIterationsByCode.entrySet( ) )
        {
            if ( mapIterationsByCode.get( entry.getKey( ) ).size( ) < 2 )
            {
                continue;
            }
            for ( Integer nIteration : entry.getValue( ) )
            {
                String strFieldName = LuceneUtils.createLuceneEntryKey( entry.getKey( ), nIteration );
                if ( setFieldNameUsed.add( strFieldName ) )
                {
                    doc.add( new StoredField( strFieldName, StringUtils.EMPTY ) );
                }
            }
        }
    }

    /**
     * Concatenates the value of the specified field in this record
     * 
     * @param formResponse the formResponse object
     *
     * @return the index
     */
    private String getContentToIndex( FormResponse formResponse )
    {

        StringBuilder sb = new StringBuilder( );

        for ( FormResponseStep formResponseStep : formResponse.getSteps( ) )
        {
            for ( FormQuestionResponse questionResponse : formResponseStep.getQuestions( ) )
            {

                // Only index the indexable entries
                if ( questionResponse.getQuestion( ).isResponsesIndexed( ) )
                {
                    Entry entry = questionResponse.getQuestion( ).getEntry( );
                    for ( Response response : questionResponse.getEntryResponse( ) )
                    {

                        String responseString = EntryTypeServiceManager.getEntryTypeService( entry ).getResponseValueForExport( entry, null, response, null );
                        if ( !StringUtils.isEmpty( responseString ) )
                        {
                            sb.append( responseString );
                            sb.append( " " );
                        }
                    }
                }
            }
        }

        return sb.toString( );
    }

    /**
     * Get the field name
     * 
     * @param responseField
     * @param response
     * @return the field name
     */
    private String getFieldName( fr.paris.lutece.plugins.genericattributes.business.Field responseField, Response response )
    {
        if ( responseField.getIdField( ) > 0 )
        {
            return String.valueOf( responseField.getIdField( ) );
        }
        if ( !StringUtils.isEmpty( responseField.getCode( ) ) )
        {
            return responseField.getCode( );
        }
        if ( !StringUtils.isEmpty( responseField.getTitle( ) ) )
        {
            return responseField.getTitle( );
        }
        return String.valueOf( response.getIdResponse( ) );
    }

    /**
     * Manage a given string null value
     * 
     * @param strValue
     * @return the string if not null, empty string otherwise
     */
    private String manageNullValue( String strValue )
    {
        if ( strValue == null )
        {
            return StringUtils.EMPTY;
        }
        return strValue;
    }


    /**
     * Gives a value Lucene accepts as one term (at most IndexWriter.MAX_TERM_LENGTH bytes in UTF-8): a longer value is cut, on a character
     * boundary. A single immense term makes Lucene refuse the document, and with it the whole batch of responses being indexed.
     *
     * @param strValue
     *            the value
     * @return the value, cut if needed
     */
    static String indexableTerm( String strValue )
    {
        if ( strValue == null || strValue.length( ) * 3 <= IndexWriter.MAX_TERM_LENGTH )
        {
            return strValue;
        }

        int nBytes = 0;
        int nIndex = 0;

        while ( nIndex < strValue.length( ) )
        {
            int nCodePoint = strValue.codePointAt( nIndex );
            int nLength = new String( Character.toChars( nCodePoint ) ).getBytes( StandardCharsets.UTF_8 ).length;

            if ( nBytes + nLength > IndexWriter.MAX_TERM_LENGTH )
            {
                return strValue.substring( 0, nIndex );
            }
            nBytes += nLength;
            nIndex += Character.charCount( nCodePoint );
        }

        return strValue;
    }
}
