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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;

import org.apache.logging.log4j.Level;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.core.LogEvent;
import org.apache.logging.log4j.core.Logger;
import org.apache.logging.log4j.core.appender.AbstractAppender;
import org.apache.logging.log4j.core.config.Property;
import org.apache.lucene.store.Directory;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import fr.paris.lutece.plugins.forms.exception.LockException;
import fr.paris.lutece.plugins.forms.business.Control;
import fr.paris.lutece.plugins.forms.business.FormQuestionResponse;
import fr.paris.lutece.plugins.forms.service.lock.LockResult;
import fr.paris.lutece.plugins.forms.service.lock.LuceneLockManager;
import fr.paris.lutece.plugins.forms.validation.AbstractNumberValidator;
import fr.paris.lutece.plugins.genericattributes.business.Response;
import fr.paris.lutece.test.LuteceTestCase;

/**
 * The messages of the classes of the plugin, taken on the logger of its package
 */
public class LuceneFormSearchIndexerLogTest extends LuteceTestCase
{
    private final List<LogEvent> _listEvents = new ArrayList<>( );
    private AbstractAppender _appender;

    @BeforeEach
    public void addAppender( )
    {
        _listEvents.clear( );
        _appender = new AbstractAppender( "junit-forms", null, null, true, Property.EMPTY_ARRAY )
        {
            @Override
            public void append( LogEvent event )
            {
                _listEvents.add( event.toImmutable( ) );
            }
        };
        _appender.start( );
        logger( ).addAppender( _appender );
    }

    @AfterEach
    public void removeAppender( )
    {
        logger( ).removeAppender( _appender );
    }

    private static Logger logger( )
    {
        return (Logger) LogManager.getLogger( "fr.paris.lutece.plugins.forms" );
    }

    @Test
    public void testUnwritableIndexIsWrittenOnceAndTheThreadIsNotInterrupted( ) throws Exception
    {
        LuceneFormSearchIndexer indexer = newIndexer( );

        indexer.fullIndexing( );
        assertFalse( Thread.interrupted( ), "The thread belongs to the scheduler of the daemons" );
        assertEquals( 1, _listEvents.size( ), "One error, with its cause" );
        assertEquals( Level.ERROR, _listEvents.get( 0 ).getLevel( ) );
        assertEquals( "junit unwritable", _listEvents.get( 0 ).getThrown( ).getMessage( ) );
        assertFalse( indexer.isRunInProgress( ) );

        _listEvents.clear( );
        indexer.incrementalIndexing( );
        assertEquals( 1, _listEvents.size( ) );
    }

    @Test
    public void testFullIndexingIsStillToDoOnlyWhenTheLockIsHeld( ) throws Exception
    {
        LuceneFormSearchIndexer failing = newIndexer( );
        failing.fullIndexing( );
        assertFalse( failing.isFullIndexingStillToDo( ), "a failed indexing is not started again by itself" );

        _listEvents.clear( );
        LuceneLockManager lockManager = (LuceneLockManager) java.lang.reflect.Proxy.newProxyInstance( LuceneLockManager.class.getClassLoader( ),
                new Class<?> [ ] { LuceneLockManager.class }, ( proxy, method, args ) -> {
                    throw new LockException( );
                } );
        LuceneFormSearchIndexer locked = new LuceneFormSearchIndexer( lockManager );
        locked.fullIndexing( );
        assertTrue( locked.isFullIndexingStillToDo( ) );
        assertEquals( 1, _listEvents.size( ) );
        assertEquals( Level.WARN, _listEvents.get( 0 ).getLevel( ) );
    }

    @Test
    public void testStopDuringAnIndexingIsAWarning( ) throws Exception
    {
        LuceneFormSearchIndexer indexer = newIndexer( );
        set( indexer, "_bRunInProgress", true );
        indexer.onBeforeShutdown( new Object( ) );
        assertEquals( 1, _listEvents.size( ) );
        assertEquals( Level.WARN, _listEvents.get( 0 ).getLevel( ) );
        assertTrue( _listEvents.get( 0 ).getMessage( ).getFormattedMessage( ).contains( "application shutdown" ) );
    }

    @Test
    public void testAnswerOfTheUserIsNotWritten( )
    {
        AbstractNumberValidator validator = new AbstractNumberValidator( "junit", "junit", null )
        {
            @Override
            public boolean validateControl( Double controlValue, Double value )
            {
                return true;
            }

            @Override
            protected String getHelpKey( )
            {
                return "";
            }

            @Override
            protected String getLabelKey( )
            {
                return "";
            }

            @Override
            protected String getOperation( )
            {
                return "";
            }
        };
        Response response = new Response( );
        response.setResponseValue( "private answer" );
        FormQuestionResponse questionResponse = new FormQuestionResponse( );
        questionResponse.setEntryResponse( new ArrayList<>( List.of( response ) ) );
        Control control = new Control( );
        // its own id: the errors are counted by control in the whole run
        control.setId( 1229 );
        control.setValue( "12" );

        assertFalse( validator.validate( questionResponse, control ) );
        assertEquals( 0, _listEvents.size( ), "what a user types is not an error" );

        control.setValue( "twelve" );
        assertFalse( validator.validate( questionResponse, control ) );
        assertEquals( 1, _listEvents.size( ), "the value of the control is a setting" );
        assertFalse( _listEvents.get( 0 ).getMessage( ).getFormattedMessage( ).contains( "private answer" ) );
    }

    private static LuceneFormSearchIndexer newIndexer( ) throws Exception
    {
        LuceneLockManager lockManager = (LuceneLockManager) java.lang.reflect.Proxy.newProxyInstance( LuceneLockManager.class.getClassLoader( ),
                new Class<?> [ ] { LuceneLockManager.class }, ( proxy, method, args ) -> (LockResult) null );
        LuceneFormSearchIndexer indexer = new LuceneFormSearchIndexer( lockManager );
        set( indexer, "_luceneFormSearchFactory", new LuceneFormSearchFactory( )
        {
            @Override
            public Directory getDirectory( ) throws IOException
            {
                throw new IOException( "junit unwritable" );
            }

            @Override
            public Directory getDirectoryTemp( ) throws IOException
            {
                throw new IOException( "junit unwritable" );
            }
        } );

        return indexer;
    }

    private static void set( Object target, String strField, Object value ) throws Exception
    {
        Field field = LuceneFormSearchIndexer.class.getDeclaredField( strField );
        field.setAccessible( true );
        field.set( target, value );
    }
}
