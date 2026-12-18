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
package fr.paris.lutece.plugins.forms.business;

import java.sql.Connection;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import fr.paris.lutece.plugins.forms.service.FormsPlugin;
import fr.paris.lutece.plugins.forms.service.cache.FormsCacheService;
import fr.paris.lutece.plugins.genericattributes.business.Entry;
import fr.paris.lutece.plugins.genericattributes.business.EntryHome;
import fr.paris.lutece.plugins.genericattributes.business.EntryType;
import fr.paris.lutece.portal.service.database.AppConnectionService;
import fr.paris.lutece.portal.service.database.PluginConnectionService;
import fr.paris.lutece.portal.service.plugin.PluginService;
import fr.paris.lutece.test.LuteceTestCase;
import fr.paris.lutece.util.pool.service.ConnectionPool;
import fr.paris.lutece.util.pool.service.ConnectionService;
import fr.paris.lutece.util.pool.service.LuteceConnectionService;
import jakarta.enterprise.inject.spi.CDI;

/**
 * The questions of a form are loaded with a single pool connection at a time: loading the step of each question while the DAOUtil of the questions is
 * still open takes a second connection, and concurrent form duplications or exports then exhaust the pool.
 */
public class QuestionDAOConnectionTest extends LuteceTestCase
{
    private static final int TIMEOUT_SECONDS = 20;

    private Form _form;
    private final List<Step> _listSteps = new ArrayList<>( );
    private final List<Question> _listQuestions = new ArrayList<>( );

    /**
     * Creates a form of two steps holding two questions each
     */
    @BeforeEach
    protected void createForm( )
    {
        _form = new Form( );
        _form.setTitle( "QuestionDAOConnectionTest" );
        _form.setBreadcrumbName( "forms.horizontalBreadcrumb" );
        FormHome.create( _form );

        for ( int i = 0; i < 2; i++ )
        {
            Step step = new Step( );
            step.setTitle( "Step " + i );
            step.setDescription( "" );
            step.setIdForm( _form.getId( ) );
            step.setInitial( i == 0 );
            StepHome.create( step );
            _listSteps.add( step );

            for ( int j = 0; j < 2; j++ )
            {
                Entry entry = new Entry( );
                EntryType entryType = new EntryType( );
                entryType.setIdType( 1 );
                entry.setEntryType( entryType );
                entry.setResourceType( Form.RESOURCE_TYPE );
                entry.setIdResource( _form.getId( ) );
                EntryHome.create( entry );

                Question question = new Question( );
                question.setTitle( "Question " + i + j );
                question.setCode( "question_" + entry.getIdEntry( ) );
                question.setColumnTitle( "column" );
                question.setIdEntry( entry.getIdEntry( ) );
                question.setIdStep( step.getId( ) );
                QuestionHome.create( question );
                _listQuestions.add( question );
            }
        }
    }

    /**
     * Removes the questions, their entries, the steps and the form
     */
    @AfterEach
    protected void removeForm( )
    {
        _listQuestions.forEach( question -> QuestionHome.remove( question.getId( ) ) );
        _listSteps.forEach( step -> StepHome.remove( step.getId( ) ) );
        FormHome.remove( _form.getId( ) );
        // the test instance is shared by the tests of the class
        _listQuestions.clear( );
        _listSteps.clear( );
    }

    /**
     * The questions of a form, with their step and entry, are read while a single connection of the pool is free
     *
     * @throws Exception
     *             if the questions cannot be read
     */
    @Test
    public void testQuestionsOfAFormNeedASingleConnection( ) throws Exception
    {
        List<Question> listQuestions = callWithASingleFreeConnection( ( ) -> QuestionHome.getListQuestionByIdForm( _form.getId( ) ) );

        assertEquals( _listQuestions.size( ), listQuestions.size( ) );
        for ( Question question : listQuestions )
        {
            assertNotNull( question.getStep( ), "the step of the question " + question.getId( ) );
            assertEquals( question.getIdStep( ), question.getStep( ).getId( ) );
            assertEquals( _form.getId( ), question.getStep( ).getIdForm( ) );
            assertNotNull( question.getEntry( ), "the entry of the question " + question.getId( ) );
            assertEquals( question.getIdEntry( ), question.getEntry( ).getIdEntry( ) );
        }
    }

    /**
     * The questions of a step are read while a single connection of the pool is free
     *
     * @throws Exception
     *             if the questions cannot be read
     */
    @Test
    public void testQuestionsOfAStepNeedASingleConnection( ) throws Exception
    {
        Step step = _listSteps.get( 1 );
        List<Question> listQuestions = callWithASingleFreeConnection( ( ) -> QuestionHome.getQuestionsListByStep( step.getId( ) ) );

        assertEquals( 2, listQuestions.size( ) );
        for ( Question question : listQuestions )
        {
            assertEquals( step.getId( ), question.getStep( ).getId( ) );
            assertEquals( step.getTitle( ), question.getStep( ).getTitle( ) );
        }
    }

    /**
     * Runs a call while all the connections of the pool of the plugin but one are held: a call that opens a second connection waits for one and times out
     *
     * @param call
     *            the call
     * @return the result of the call
     * @throws Exception
     *             if the call fails
     */
    private <T> T callWithASingleFreeConnection( Callable<T> call ) throws Exception
    {
        PluginConnectionService pluginConnectionService = PluginService.getPlugin( FormsPlugin.PLUGIN_NAME ).getConnectionService( );
        ConnectionPool pool = null;
        for ( ConnectionService connectionService : AppConnectionService.getPoolManager( ).getPools( ) )
        {
            if ( connectionService instanceof LuteceConnectionService luteceConnectionService
                    && connectionService.getPoolName( ).equals( pluginConnectionService.getPoolName( ) ) )
            {
                pool = luteceConnectionService.getConnectionPool( );
            }
        }
        Assumptions.assumeTrue( pool != null && pool.getMaxConnectionCount( ) > 0, "a Lutece pool with a maximum number of connections" );

        // the steps are read from the database, not from the cache
        CDI.current( ).select( FormsCacheService.class ).get( ).resetCache( );

        List<Connection> listHeld = new ArrayList<>( );
        ExecutorService executor = Executors.newSingleThreadExecutor( );
        try
        {
            while ( pool.getBusyConnectionCount( ) < pool.getMaxConnectionCount( ) - 1 )
            {
                listHeld.add( pluginConnectionService.getConnection( ) );
            }

            Future<T> future = executor.submit( call );
            try
            {
                return future.get( TIMEOUT_SECONDS, TimeUnit.SECONDS );
            }
            catch( TimeoutException e )
            {
                fail( "The call waits for a second connection of the pool: a connection is opened while another one is still held" );
                return null;
            }
        }
        finally
        {
            listHeld.forEach( pluginConnectionService::freeConnection );
            executor.shutdown( );
            executor.awaitTermination( TIMEOUT_SECONDS * 5L, TimeUnit.SECONDS );
        }
    }
}
