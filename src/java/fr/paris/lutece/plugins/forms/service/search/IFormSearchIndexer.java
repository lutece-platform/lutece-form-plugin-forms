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

import java.util.List;

import fr.paris.lutece.portal.service.plugin.Plugin;

/**
 *
 * IFormSearchIndexer
 *
 */
public interface IFormSearchIndexer
{

    /**
     * Directly index one document
     * 
     * @param nIdFormResponse
     * @param nIdTask
     */
    void indexDocument( int nIdFormResponse, int nIdTask, Plugin plugin );

    /**
     * add an indexer action
     * 
     * @param nIdFormResponse
     * @param nIdTask
     */
    void addIndexerAction( int nIdFormResponse, int nIdTask, Plugin plugin );

    /**
     * Launch incremental Indexing
     *
     * @return String trace
     */
    String incrementalIndexing();

    /**
     * Launch full Indexing
     *
     * @return String trace
     */
    String fullIndexing();

    /**
     * return true if the indexer is initialized
     *
     * @return true if the indexer is initialized
     */
    boolean isIndexerInitialized();

    /**
     * Gives the number of form responses written in the index since the last call
     *
     * @return the number of form responses, 0 if the indexer does not count them
     */
    default int takeIndexedCount( )
    {
        return 0;
    }

    /**
     * Gives the ids of the form responses that could not be indexed since the last call
     *
     * @return the ids, empty if the indexer does not know them
     */
    default List<Integer> takeFailedResponses( )
    {
        return List.of( );
    }

    /**
     * Tells if the last full indexing did not run to its end for a reason that does not come from the indexing itself: another instance is indexing, or
     * this one stops. The request of a full indexing is then kept for the next run.
     *
     * @return true if the full indexing is still to be done
     */
    default boolean isFullIndexingStillToDo( )
    {
        return false;
    }

}
