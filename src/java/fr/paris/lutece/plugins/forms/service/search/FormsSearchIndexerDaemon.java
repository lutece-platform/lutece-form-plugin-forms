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

import org.apache.logging.log4j.Logger;
import org.apache.logging.log4j.LogManager;
import java.util.List;
import fr.paris.lutece.portal.service.daemon.Daemon;
import fr.paris.lutece.portal.service.datastore.DatastoreService;
import fr.paris.lutece.portal.service.util.AppPropertiesService;
import jakarta.enterprise.inject.spi.CDI;
/**
 * FormsSearchIndexerDaemon
 */
public class FormsSearchIndexerDaemon extends Daemon {
    private static final Logger LOGGER = LogManager.getLogger( );
    private static final int MAX_IDS = 20;

    public static final String DAEMON_ID = "formsIndexerDaemon";
    public static final String DATASTORE_DAEMON_MODE = "forms.index.full";
    public static final String DATASTORE_DAEMON_MODE_FULL = DatastoreService.VALUE_TRUE;
    public static final String DATASTORE_DAEMON_MODE_INCREMENTAL = DatastoreService.VALUE_FALSE;
    private static final boolean INDEXER_AUTO_INITIALIZE  = AppPropertiesService.getPropertyBoolean( "forms.index.writer.auto.initialize", true );

    private IFormSearchIndexer _formSearchIndexer = CDI.current( ).select( IFormSearchIndexer.class ).get( );

    /**
     * {@inheritDoc}
     */
    @Override
    public void run() {

        boolean bFull = (INDEXER_AUTO_INITIALIZE && !_formSearchIndexer.isIndexerInitialized( )) ||
                DATASTORE_DAEMON_MODE_FULL.equals(DatastoreService.getDataValue(DATASTORE_DAEMON_MODE,DATASTORE_DAEMON_MODE_INCREMENTAL));

        if( bFull )
        {
            boolean bStillToDo = false;
            try
            {
                setLastRunLogs( _formSearchIndexer.fullIndexing() );
                bStillToDo = _formSearchIndexer.isFullIndexingStillToDo( );
            }
            finally
            {
                // a failed indexing is not started again by itself, it would fail at each run
                if ( !bStillToDo )
                {
                    DatastoreService.setDataValue(DATASTORE_DAEMON_MODE,DATASTORE_DAEMON_MODE_INCREMENTAL);
                }
            }
        }
        else
        {
            setLastRunLogs( _formSearchIndexer.incrementalIndexing( ) );
        }

        countHandled( bFull ? "form response(s) indexed by the full indexing" : "form response(s) indexed", _formSearchIndexer.takeIndexedCount( ) );

        List<Integer> listFailed = _formSearchIndexer.takeFailedResponses( );
        listFailed.forEach( nId -> countFailed( ) );
        if ( !listFailed.isEmpty( ) )
        {
            LOGGER.warn( "{} form response(s) not indexed, the first ones: {}. {}", listFailed.size( ), listFailed.subList( 0, Math.min( MAX_IDS, listFailed.size( ) ) ),
                    bFull ? "Those that have no change waiting are not in the index until the next full indexing" : "They are tried again at the next run" );
        }

    }
}
