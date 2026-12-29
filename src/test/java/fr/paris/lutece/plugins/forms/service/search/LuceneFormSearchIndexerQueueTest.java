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

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import org.apache.lucene.analysis.standard.StandardAnalyzer;
import org.apache.lucene.document.Document;
import org.apache.lucene.document.IntPoint;
import org.apache.lucene.index.IndexWriter;
import org.apache.lucene.index.IndexWriterConfig;
import org.apache.lucene.store.ByteBuffersDirectory;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import fr.paris.lutece.plugins.forms.business.Form;
import fr.paris.lutece.plugins.forms.business.FormHome;
import fr.paris.lutece.plugins.forms.business.FormResponse;
import fr.paris.lutece.plugins.forms.business.form.search.FormResponseSearchItem;
import fr.paris.lutece.plugins.forms.business.form.search.IndexerAction;
import fr.paris.lutece.plugins.forms.business.form.search.IndexerActionHome;
import fr.paris.lutece.plugins.forms.service.FormsPlugin;
import fr.paris.lutece.plugins.workflowcore.service.state.IStateService;
import fr.paris.lutece.portal.service.plugin.Plugin;
import fr.paris.lutece.portal.service.plugin.PluginService;
import fr.paris.lutece.test.LuteceTestCase;
import jakarta.enterprise.inject.spi.CDI;

/**
 * A form response whose document cannot be built keeps its action in the queue and its former document in the index
 */
public class LuceneFormSearchIndexerQueueTest extends LuteceTestCase
{
    private static final int ID_BROKEN = 987001;
    private static final int ID_REMOVED = 987002;

    private Plugin _plugin;
    private Form _form;

    @BeforeEach
    public void createForm( )
    {
        _plugin = PluginService.getPlugin( FormsPlugin.PLUGIN_NAME );
        _form = new Form( );
        _form.setTitle( "junit queue" );
        _form.setBreadcrumbName( "forms.horizontalBreadcrumb" );
        FormHome.create( _form );
    }

    @AfterEach
    public void removeData( )
    {
        IndexerActionHome.remove( actions( ).stream( ).map( IndexerAction::getIdAction ).collect( Collectors.toList( ) ), _plugin );
        FormHome.remove( _form.getId( ) );
    }

    @Test
    public void testResponseThatCannotBeIndexedStaysInTheQueue( ) throws Exception
    {
        queue( ID_BROKEN );
        queue( ID_REMOVED );
        // no date of creation: its document cannot be built
        FormResponse broken = new FormResponse( );
        broken.setId( ID_BROKEN );
        broken.setFormId( _form.getId( ) );
        broken.setSteps( new ArrayList<>( ) );

        LuceneFormSearchIndexer indexer = new LuceneFormSearchIndexer( null );
        set( indexer, "_luceneFormSearchFactory", new LuceneFormSearchFactory( ) );
        set( indexer, "_stateServiceInstance", CDI.current( ).select( IStateService.class ) );
        try ( IndexWriter writer = new IndexWriter( new ByteBuffersDirectory( ), new IndexWriterConfig( new StandardAnalyzer( ) ) ) )
        {
            set( indexer, "_indexWriter", writer );
            Document former = new Document( );
            former.add( new IntPoint( FormResponseSearchItem.FIELD_ID_FORM_RESPONSE, ID_BROKEN ) );
            writer.addDocument( former );
            writer.commit( );

            Method method = LuceneFormSearchIndexer.class.getDeclaredMethod( "indexFormResponseList", List.class, List.class, boolean.class, Plugin.class );
            method.setAccessible( true );
            Object failed = method.invoke( indexer, List.of( broken ), actions( ), true, _plugin );

            assertEquals( Set.of( ID_BROKEN ), failed );
            assertEquals( 1, writer.getDocStats( ).numDocs, "the former document stays" );
        }
        assertEquals( List.of( ID_BROKEN ), actions( ).stream( ).map( IndexerAction::getIdFormResponse ).collect( Collectors.toList( ) ) );
    }

    private void queue( int nIdFormResponse )
    {
        IndexerAction action = new IndexerAction( );
        action.setIdFormResponse( nIdFormResponse );
        action.setIdTask( IndexerAction.TASK_MODIFY );
        IndexerActionHome.create( action, _plugin );
    }

    private List<IndexerAction> actions( )
    {
        return IndexerActionHome.getList( _plugin ).stream( )
                .filter( action -> action.getIdFormResponse( ) == ID_BROKEN || action.getIdFormResponse( ) == ID_REMOVED ).collect( Collectors.toList( ) );
    }

    private static void set( Object target, String strField, Object value ) throws Exception
    {
        Field field = LuceneFormSearchIndexer.class.getDeclaredField( strField );
        field.setAccessible( true );
        field.set( target, value );
    }
}
