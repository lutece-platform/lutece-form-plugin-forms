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

import fr.paris.lutece.plugins.forms.business.form.FormItemSortConfig;
import fr.paris.lutece.plugins.forms.business.form.LuceneQueryBuilder;
import fr.paris.lutece.plugins.forms.business.form.column.querypart.IFormColumnQueryPart;
import fr.paris.lutece.plugins.forms.business.form.filter.querypart.IFormFilterQueryPart;
import fr.paris.lutece.plugins.forms.business.form.panel.FormPanel;
import fr.paris.lutece.plugins.forms.business.form.panel.initializer.querypart.IFormPanelInitializerQueryPart;
import fr.paris.lutece.plugins.forms.business.form.search.FormResponseSearchItem;
import fr.paris.lutece.portal.service.search.IndexationService;
import fr.paris.lutece.portal.service.search.LuceneSearchEngine;
import fr.paris.lutece.portal.service.search.SearchItem;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.IOException;
import java.nio.file.NoSuchFileException;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import org.apache.commons.lang3.StringUtils;
import fr.paris.lutece.portal.service.util.RepeatedErrorLog;
import org.apache.lucene.document.Document;
import org.apache.lucene.queryparser.classic.ParseException;
import org.apache.lucene.queryparser.classic.QueryParser;
import org.apache.lucene.search.BooleanClause;
import org.apache.lucene.search.BooleanQuery;
import org.apache.lucene.search.IndexSearcher;
import org.apache.lucene.search.Query;
import org.apache.lucene.search.ScoreDoc;
import org.apache.lucene.search.Sort;
import org.apache.lucene.search.SortField;
import org.apache.lucene.search.SortedNumericSortField;
import org.apache.lucene.search.SortedSetSelector;
import org.apache.lucene.search.SortedSetSortField;
import org.apache.lucene.search.TopDocs;

@ApplicationScoped
public class LuceneFormSearchEngine implements IFormSearchEngine
{
    private static final Logger LOGGER = LogManager.getLogger( );
    private static final RepeatedErrorLog SEARCH_ERRORS = new RepeatedErrorLog( LOGGER );
    private static final String KEY_SEARCH = "search";
    private static final String KEY_NO_INDEX = "no index";
    public static final String BEAN_NAME = "forms.luceneFormsSearchEngine";

    @Inject
    private LuceneFormSearchFactory _luceneFormSearchFactory;

    /**
     * {@inheritDoc }
     */
    @Override
    public List<Integer> getSearchResults( FormSearchConfig formSearchConfig )
    {
        ArrayList<Integer> listResults = new ArrayList<>( );
        IndexSearcher searcher = null;

        try
        {
            searcher = _luceneFormSearchFactory.acquireSearcher( );
            if ( searcher == null )
            {
                SEARCH_ERRORS.warnWithoutException( KEY_NO_INDEX, "The index of the form responses does not exist yet: the search gives no result until the first indexing", new NoSuchFileException( "index" ) );
                return listResults;
            }

            QueryParser qpContent = new QueryParser( SearchItem.FIELD_CONTENTS, IndexationService.getAnalyser( ) );
            QueryParser qpDateCreation = new QueryParser( FormResponseSearchItem.FIELD_DATE_CREATION, IndexationService.getAnalyser( ) );
            QueryParser qpDateUpdate = new QueryParser( FormResponseSearchItem.FIELD_DATE_UPDATE, IndexationService.getAnalyser( ) );
            QueryParser qpGuid = new QueryParser( FormResponseSearchItem.FIELD_GUID, IndexationService.getAnalyser( ) );

            String searchedText = normalizeSearchText( formSearchConfig.getSearchedText( ) );

            BooleanQuery.Builder queryBuilder = new BooleanQuery.Builder( );
            for ( QueryParser queryParser : List.of( qpContent, qpDateCreation, qpDateUpdate, qpGuid ) )
            {
                queryParser.setDefaultOperator( QueryParser.Operator.AND );
                Query query = parseSearchedText( queryParser, searchedText );
                if ( query != null )
                {
                    queryBuilder.add( query, BooleanClause.Occur.SHOULD );
                }
            }
            BooleanQuery queryMulti = queryBuilder.build( );
            if ( queryMulti.clauses( ).isEmpty( ) )
            {
                return listResults;
            }

            TopDocs topDocs = searcher.search( queryMulti, LuceneSearchEngine.MAX_RESPONSES );
            ScoreDoc [ ] hits = topDocs.scoreDocs;

            for ( int i = 0; i < hits.length; i++ )
            {
                Document document = searcher.doc( hits [i].doc );
                SearchItem si = new SearchItem( document );
                listResults.add( Integer.parseInt( si.getId( ) ) );
            }
            searchDone( );
        }
        catch ( Exception e )
        {
            SEARCH_ERRORS.error( KEY_SEARCH, "The search in the index of the form responses failed", e );
        }
        finally
        {
            releaseSearcherQuietly( searcher );
        }

        return listResults;
    }

    /**
     * Parse the searched text with the Lucene syntax. A text that is not a valid Lucene query (an unclosed quote or
     * group, a special character...) is searched as literal text.
     *
     * @param queryParser
     *            the parser of the searched field
     * @param strSearchedText
     *            the searched text
     * @return the query, or null when the text gives no query
     */
    private Query parseSearchedText( QueryParser queryParser, String strSearchedText )
    {
        try
        {
            return queryParser.parse( strSearchedText );
        }
        catch( ParseException e )
        {
            LOGGER.debug( "Forms search: the searched text is not a valid Lucene query, it is searched as literal text" );
        }
        try
        {
            return queryParser.parse( QueryParser.escape( strSearchedText ) );
        }
        catch( ParseException e )
        {
            LOGGER.debug( "Forms search: the searched text cannot be searched on the field {}", queryParser.getField( ) );
            return null;
        }
    }

    private String normalizeSearchText( String text )
    {
        if ( StringUtils.isEmpty( text ) )
        {
            return text;
        }
        return Normalizer.normalize( text, Normalizer.Form.NFD ).replaceAll( "\\p{M}", "" );
    }

    /**
     * {@inheritDoc }
     */
    @Override
    public List<Integer> getSearchResults( String strSearchText )
    {
        FormSearchConfig config = new FormSearchConfig( );
        config.setSearchedText( strSearchText );
        return getSearchResults( config );
    }

    /**
     * {@inheritDoc }
     */
    @Override
    public List<FormResponseSearchItem> getSearchResults( List<IFormPanelInitializerQueryPart> listFormPanelInitializerQueryPart,
            List<IFormColumnQueryPart> listFormColumnQueryPart, List<IFormFilterQueryPart> listFormFilterQueryPart, FormItemSortConfig sortConfig,
            int nStartIndex, int nPageSize, FormPanel formPanel )
    {

        // Build the query to execute
        Query query = LuceneQueryBuilder.buildQuery( listFormPanelInitializerQueryPart, listFormFilterQueryPart );

        // Build the sort
        Sort sort = buildLuceneSort( sortConfig );

        List<FormResponseSearchItem> listResults = new ArrayList<>( );
        IndexSearcher searcher = null;

        try
        {
            searcher = _luceneFormSearchFactory.acquireSearcher( );
            if ( searcher == null )
            {
                SEARCH_ERRORS.warnWithoutException( KEY_NO_INDEX, "The index of the form responses does not exist yet: the search gives no result until the first indexing", new NoSuchFileException( "index" ) );
                return listResults;
            }

            TopDocs topDocs;
            if ( sort != null )
            {
                topDocs = searcher.search( query, LuceneSearchEngine.MAX_RESPONSES, sort );
            }
            else
            {
                topDocs = searcher.search( query, LuceneSearchEngine.MAX_RESPONSES );
            }
            ScoreDoc [ ] hits = topDocs.scoreDocs;

            int nMaxIndex = hits.length;
            if ( nPageSize > 0 )
            {
                nMaxIndex = Math.min( nStartIndex + nPageSize, hits.length );
            }
            formPanel.setTotalFormResponseItemCount( hits.length );
            for ( int i = nStartIndex; i < nMaxIndex; i++ )
            {
                Document document = searcher.doc( hits [i].doc );
                listResults.add( new FormResponseSearchItem( document ) );
            }
            searchDone( );
        }
        catch ( IOException e )
        {
            SEARCH_ERRORS.error( KEY_SEARCH, "The search in the index of the form responses failed", e );
        }
        finally
        {
            releaseSearcherQuietly( searcher );
        }

        return listResults;
    }

    /**
     * Ends the failures of the search
     */
    private static void searchDone( )
    {
        long lFailures = SEARCH_ERRORS.end( KEY_SEARCH ) + SEARCH_ERRORS.end( KEY_NO_INDEX );
        if ( lFailures > 0 )
        {
            LOGGER.info( "The index of the form responses is searched again after {} failure(s) on this instance", lFailures );
        }
    }

    private void releaseSearcherQuietly( IndexSearcher searcher )
    {
        if ( searcher == null )
        {
            return;
        }
        try
        {
            _luceneFormSearchFactory.releaseSearcher( searcher );
        }
        catch ( IOException e )
        {
            LOGGER.error( "Unable to release Lucene searcher", e );
        }
    }

    /**
     * Build the Lucene Sort obj
     * 
     * @param sortConfig
     *            The sort config
     * @return the Lucene Sort obj
     */
    private Sort buildLuceneSort( FormItemSortConfig sortConfig )
    {
        if ( sortConfig != null )
        {
            String strAttributeName = sortConfig.getSortAttributeName( );
            if ( strAttributeName != null )
            {
                if ( strAttributeName.endsWith( FormResponseSearchItem.FIELD_DATE_SUFFIX ) )
                {
                    return new Sort( new SortedNumericSortField( strAttributeName, SortField.Type.LONG, !sortConfig.isAscSort( ) ) );
                }
                if ( strAttributeName.endsWith( FormResponseSearchItem.FIELD_INT_SUFFIX ) )
                {
                    return new Sort( new SortedNumericSortField( strAttributeName, SortField.Type.INT, !sortConfig.isAscSort( ) ) );
                }

                return new Sort(
                        new SortedSetSortField( strAttributeName, !sortConfig.isAscSort( ), SortedSetSelector.Type.MIN ),
                        new SortField( FormResponseSearchItem.FIELD_ID_FORM_RESPONSE, SortField.Type.INT ) );
            }
        }

        return null;
    }

}
