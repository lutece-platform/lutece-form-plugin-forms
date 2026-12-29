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

import java.sql.Statement;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;

import fr.paris.lutece.portal.service.plugin.Plugin;
import fr.paris.lutece.portal.service.util.AppException;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import fr.paris.lutece.util.sql.DAOUtil;
import jakarta.enterprise.context.ApplicationScoped;

/**
 * This class provides Data Access methods for Form objects
 */
@ApplicationScoped
public final class FormResponseDAO implements IFormResponseDAO
{
    private static final Logger LOGGER = LogManager.getLogger( );
    // Constants
    private static final String SQL_QUERY_SELECTALL = "SELECT id_response, id_form, guid, creation_date, update_date, from_save, status,role, admin, update_date_status FROM forms_response";
    private static final String SQL_QUERY_SELECT_ID = "SELECT id_response FROM forms_response";
    private static final String SQL_QUERY_COUNT_ALL = "SELECT COUNT(*) FROM forms_response";
    private static final String SQL_QUERY_SELECTALL_BY_ID_FORM = SQL_QUERY_SELECTALL + " WHERE id_form = ? ";
    private static final String SQL_QUERY_SELECT = SQL_QUERY_SELECTALL + " WHERE id_response = ?";
    private static final String SQL_QUERY_INSERT = "INSERT INTO forms_response ( id_form, guid, creation_date, update_date, from_save, status, role, admin, update_date_status ) VALUES ( ?, ?, ?, ?, ?, ?, ?, ?, ? ) ";
    private static final String SQL_QUERY_DELETE = "DELETE FROM forms_response WHERE id_response = ? ";
    private static final String SQL_QUERY_DELETE_IF_DRAFT = SQL_QUERY_DELETE + " AND from_save = 1 ";
    private static final String SQL_QUERY_DELETE_BY_FORM = "DELETE FROM forms_response WHERE id_form = ? ";
    private static final String SQL_QUERY_UPDATE = "UPDATE forms_response SET id_form = ?, guid = ?, update_date = ?, from_save = ?, status = ?, role = ?, admin = ?, update_date_status = ? WHERE id_response = ?";
    private static final String SQL_QUERY_UPDATE_IF_DRAFT = SQL_QUERY_UPDATE + " AND from_save = 1";
    private static final String SQL_QUERY_SELECT_FOR_BACKUP = SQL_QUERY_SELECTALL + " WHERE guid = ? AND id_form = ? AND from_save = ? ";
    private static final String SQL_QUERY_SELECT_FOR_BACKUP_BO = SQL_QUERY_SELECTALL + " WHERE admin = ? AND id_form = ? AND from_save = ? ";
    private static final String SQL_QUERY_SELECT_ALL_BY_USER = SQL_QUERY_SELECTALL + " WHERE guid = ? AND from_save = 0 ";
    private static final String SQL_QUERY_SELECT_ALL_BY_ROLE = SQL_QUERY_SELECTALL + " WHERE from_save = 0 AND role IN ( ? ";
    private static final String SQL_QUERY_SELECT_BY_LIST_FORM_RESPONSE = SQL_QUERY_SELECTALL + " WHERE id_response IN (?";
    private static final String SQL_CLOSE_PARENTHESIS = " ) ";
    private static final String SQL_ADITIONAL_PARAMETER = ",?";

    private static final String SQL_QUERY_SELECT_BY_FILTER = SQL_QUERY_SELECTALL + " WHERE 1=1 ";
    private static final String CONSTANT_AND_IDFORM  = " AND id_form IN (?";
    private static final String CONSTANT_AND_FROMSAVE  = " AND from_save = ?";
    private static final String CONSTANT_AND_AFTER_DATEUPDATE  = " AND update_date < ?";


    /**
     * {@inheritDoc }
     */
    @Override
    public void insert( FormResponse formResponse, Plugin plugin )
    {
        try ( DAOUtil daoUtil = new DAOUtil( SQL_QUERY_INSERT, Statement.RETURN_GENERATED_KEYS, plugin ) )
        {
            int nIndex = 1;
            daoUtil.setInt( nIndex++, formResponse.getFormId( ) );
            daoUtil.setString( nIndex++, formResponse.getGuid( ) );

            Timestamp timestampCurrentTime = new Timestamp( System.currentTimeMillis( ) );
            daoUtil.setTimestamp( nIndex++, timestampCurrentTime );
            daoUtil.setTimestamp( nIndex++, timestampCurrentTime );
            daoUtil.setBoolean( nIndex++, formResponse.isFromSave( ) );
            daoUtil.setInt( nIndex++, formResponse.getStatus( ) );
            daoUtil.setString( nIndex++, formResponse.getRole( ) );
            daoUtil.setString( nIndex++, formResponse.getAdmin( ) );
            daoUtil.setTimestamp( nIndex++, timestampCurrentTime );
            daoUtil.executeUpdate( );

            if ( daoUtil.nextGeneratedKey( ) )
            {
                formResponse.setId( daoUtil.getGeneratedKeyInt( 1 ) );
                // the same object may be updated later, and the column does not accept an empty date
                formResponse.setUpdateStatus( timestampCurrentTime );
            }
        }
    }

    /**
     * {@inheritDoc }
     */
    @Override
    public FormResponse load( int nKey, Plugin plugin )
    {
        FormResponse formResponse = null;
        try ( DAOUtil daoUtil = new DAOUtil( SQL_QUERY_SELECT, plugin ) )
        {
            daoUtil.setInt( 1, nKey );
            daoUtil.executeQuery( );

            if ( daoUtil.next( ) )
            {
                formResponse = dataToObject( daoUtil );
            }
        }

        return formResponse;
    }

    /**
     * {@inheritDoc }
     */
    @Override
    public void delete( int nKey, Plugin plugin )
    {
        try ( DAOUtil daoUtil = new DAOUtil( SQL_QUERY_DELETE, plugin ) )
        {
            daoUtil.setInt( 1, nKey );
            daoUtil.executeUpdate( );
        }

    }

    /**
     * {@inheritDoc }
     */
    @Override
    public void store( FormResponse formResponse, Plugin plugin )
    {
        update( formResponse, SQL_QUERY_UPDATE, plugin );
    }

    /**
     * {@inheritDoc }
     */
    @Override
    public boolean storeIfDraft( FormResponse formResponse, Plugin plugin )
    {
        return update( formResponse, SQL_QUERY_UPDATE_IF_DRAFT, plugin ) == 1;
    }

    /**
     * {@inheritDoc }
     */
    @Override
    public boolean deleteIfDraft( int nKey, Plugin plugin )
    {
        try ( DAOUtil daoUtil = new DAOUtil( SQL_QUERY_DELETE_IF_DRAFT, plugin ) )
        {
            daoUtil.setInt( 1, nKey );
            daoUtil.executeUpdate( );

            return daoUtil.getReturnedRowCount( ) == 1;
        }
    }

    /**
     * Update a form response with the given query
     * 
     * @param formResponse
     *            the form response
     * @param strQuery
     *            the update query
     * @param plugin
     *            the Plugin
     * @return the number of rows updated
     */
    private int update( FormResponse formResponse, String strQuery, Plugin plugin )
    {
        try ( DAOUtil daoUtil = new DAOUtil( strQuery, plugin ) )
        {
            int nIndex = 1;
            daoUtil.setInt( nIndex++, formResponse.getFormId( ) );
            daoUtil.setString( nIndex++, formResponse.getGuid( ) );

            Timestamp timestampCurrentTime = new Timestamp( System.currentTimeMillis( ) );
            daoUtil.setTimestamp( nIndex++, timestampCurrentTime );
            daoUtil.setBoolean( nIndex++, formResponse.isFromSave( ) );
            daoUtil.setInt( nIndex++, formResponse.getStatus( ) );
            daoUtil.setString( nIndex++, formResponse.getRole( ) );
            daoUtil.setString( nIndex++, formResponse.getAdmin( ) );
            daoUtil.setTimestamp( nIndex++, formResponse.getUpdateStatus( ) );
            daoUtil.setInt( nIndex++, formResponse.getId( ) );

            daoUtil.executeUpdate( );

            return daoUtil.getReturnedRowCount( );
        }
    }

    /**
     * {@inheritDoc }
     */
    @Override
    public List<FormResponse> selectFormResponseList( Plugin plugin )
    {
        List<FormResponse> formResponseList = new ArrayList<>( );
        try ( DAOUtil daoUtil = new DAOUtil( SQL_QUERY_SELECTALL, plugin ) )
        {
            daoUtil.executeQuery( );

            while ( daoUtil.next( ) )
            {
                formResponseList.add( dataToObject( daoUtil ) );
            }
        }
        return formResponseList;
    }

    /**
     * {@inheritDoc }
     */
    @Override
    public int countAllFormResponses( Plugin plugin )
    {
        try ( DAOUtil daoUtil = new DAOUtil( SQL_QUERY_COUNT_ALL, plugin ) )
        {
            daoUtil.executeQuery( );

            return daoUtil.next( ) ? daoUtil.getInt( 1 ) : 0;
        }
    }

    /**
     * {@inheritDoc }
     */
    @Override
    public List<Integer> selectAllFormResponsesId( Plugin plugin )
    {
        List<Integer> formResponseIdList = new ArrayList<>( );

        try ( DAOUtil daoUtil = new DAOUtil( SQL_QUERY_SELECT_ID, plugin ) )
        {
            daoUtil.executeQuery( );

            while ( daoUtil.next( ) )
            {
                formResponseIdList.add( daoUtil.getInt( 1 ) );
            }
        }
        return formResponseIdList;
    }

    /**
     * {@inheritDoc }
     */
    @Override
    public List<FormResponse> selectFormResponseListUncompleteByIdForm( int nIdForm, Plugin plugin )
    {
        List<FormResponse> formResponseList = new ArrayList<>( );

        try ( DAOUtil daoUtil = new DAOUtil( SQL_QUERY_SELECTALL_BY_ID_FORM, plugin ) )
        {
            daoUtil.setInt( 1, nIdForm );
            daoUtil.executeQuery( );

            while ( daoUtil.next( ) )
            {
                formResponseList.add( dataToObject( daoUtil ) );
            }
        }

        return formResponseList;
    }

    /**
     * {@inheritDoc }
     */
    @Override
    public List<FormResponse> selectFormResponseByUser( String strGuid, int nIdForm, boolean fromBackup, Plugin plugin )
    {
        List<FormResponse> list = new ArrayList<>( );

        try ( DAOUtil daoUtil = new DAOUtil( SQL_QUERY_SELECT_FOR_BACKUP, plugin ) )
        {
            daoUtil.setString( 1, strGuid );
            daoUtil.setInt( 2, nIdForm );
            daoUtil.setBoolean( 3, fromBackup );
            daoUtil.executeQuery( );

            while ( daoUtil.next( ) )
            {
                list.add( dataToObject( daoUtil ) );
            }
        }
        return list;
    }
    
    /**
     * {@inheritDoc }
     */
    @Override
    public List<FormResponse> selectFormResponseByAdmin( String strAdmin, int nIdForm, boolean fromBackup, Plugin plugin )
    {
        List<FormResponse> list = new ArrayList<>( );

        try ( DAOUtil daoUtil = new DAOUtil( SQL_QUERY_SELECT_FOR_BACKUP_BO, plugin ) )
        {
            daoUtil.setString( 1, strAdmin );
            daoUtil.setInt( 2, nIdForm );
            daoUtil.setBoolean( 3, fromBackup );
            daoUtil.executeQuery( );

            while ( daoUtil.next( ) )
            {
                list.add( dataToObject( daoUtil ) );
            }
        }
        return list;
    }

    @Override
    public List<FormResponse> selectAllCompletedFormResponseByUser( String strGuid, Plugin plugin )
    {
        List<FormResponse> list = new ArrayList<>( );

        try ( DAOUtil daoUtil = new DAOUtil( SQL_QUERY_SELECT_ALL_BY_USER, plugin ) )
        {
            daoUtil.setString( 1, strGuid );
            daoUtil.executeQuery( );

            while ( daoUtil.next( ) )
            {
                list.add( dataToObject( daoUtil ) );
            }
        }
        return list;
    }
    @Override
    public List<FormResponse> selectFormResponseByRole( List<String> listRole, Plugin plugin )
    {
    	 List<FormResponse> list = new ArrayList<>( );

    	 int nlistRole = listRole.size( );

         if ( nlistRole > 0 )
         {
             StringBuilder sbSQL = new StringBuilder( SQL_QUERY_SELECT_ALL_BY_ROLE );

             for ( int i = 1; i < nlistRole; i++ )
             {
                 sbSQL.append( SQL_ADITIONAL_PARAMETER );
             }

             sbSQL.append( SQL_CLOSE_PARENTHESIS );

             try ( DAOUtil daoUtil = new DAOUtil( sbSQL.toString( ), plugin ) )
             {
            	 for ( int i = 0; i < nlistRole; i++ )
                 {
                     daoUtil.setString( i+1 , listRole.get( i ) );
                 }
	             daoUtil.executeQuery( );
	
	             while ( daoUtil.next( ) )
	             {
	                 list.add( dataToObject( daoUtil ) );
	             }
             }
         }
         return list;
    }


    /**
     * {@inheritDoc}
     */
    @Override
    public List<FormResponse> selectFormResponseByPrimaryKeyList( List<Integer> listIdFormResponse, Plugin plugin )
    {
        List<FormResponse> list = new ArrayList<>( );
        int nlistIdFormResponseSize = listIdFormResponse.size( );

        if ( nlistIdFormResponseSize > 0 )
        {
            StringBuilder sbSQL = new StringBuilder( SQL_QUERY_SELECT_BY_LIST_FORM_RESPONSE );

            for ( int i = 1; i < nlistIdFormResponseSize; i++ )
            {
                sbSQL.append( SQL_ADITIONAL_PARAMETER );
            }

            sbSQL.append( SQL_CLOSE_PARENTHESIS );

            try ( DAOUtil daoUtil = new DAOUtil( sbSQL.toString( ), plugin ) )
            {

                for ( int i = 0; i < nlistIdFormResponseSize; i++ )
                {
                    daoUtil.setInt( i + 1, listIdFormResponse.get( i ) );
                }

                daoUtil.executeQuery( );

                while ( daoUtil.next( ) )
                {
                    list.add( dataToObject( daoUtil ) );
                }
            }
        }
        return list;
    }

    /**
     * {@inheritDoc }
     */
    @Override
    public void deleteByForm( int nIdForm, Plugin plugin )
    {
        try ( DAOUtil daoUtil = new DAOUtil( SQL_QUERY_DELETE_BY_FORM, plugin ) )
        {
            daoUtil.setInt( 1, nIdForm );
            daoUtil.executeUpdate( );
        }
    }

    @Override
    public List<FormResponse> getFormResponseByFilter( FormResponseFilter formResponseFilter, Plugin plugin )
    {
        List<FormResponse> list = new ArrayList<>( );

        String filterSQL = filterBuildSql( formResponseFilter );

        if( filterSQL != null )
        {
            String sSQL = SQL_QUERY_SELECT_BY_FILTER +
                    filterSQL;


            try ( DAOUtil daoUtil = new DAOUtil(sSQL, plugin ) )
            {
                if ( filterInsertData( formResponseFilter , daoUtil ) == -1 )
                {
                    return list;
                }

                daoUtil.executeQuery( );

                while ( daoUtil.next( ) )
                {
                    list.add( dataToObject( daoUtil ) );
                }
            }
        }

        return list;
    }

    /**
     * Create condition sql for where filter
     *
     * @param filter the filter
     * @return sql filter, null if the request can t give data
     */
    private String filterBuildSql(FormResponseFilter filter )
    {
        if( filter.containsListIdForm() && filter.getListIdForm().isEmpty() )
        {
            return null;
        }

        StringBuilder sbSQL = new StringBuilder();
        if ( filter.containsListIdForm() )
        {
            sbSQL.append(CONSTANT_AND_IDFORM );
            sbSQL.append(SQL_ADITIONAL_PARAMETER.repeat(Math.max(0, filter.getListIdForm().size() - 1)));
            sbSQL.append(SQL_CLOSE_PARENTHESIS);
        }

        if ( filter.containsFromSave() )
        {
            sbSQL.append( CONSTANT_AND_FROMSAVE );
        }

        if ( filter.containsAfterDateUpdate() )
        {
            sbSQL.append( CONSTANT_AND_AFTER_DATEUPDATE );
        }

        return sbSQL.toString();
    }

    /**
     * insert filter data in DAOUtil, on the same order of filterBuildSql
     *
     * @param filter the filter
     * @param daoUtil the daoUtil
     * @return index of inserted data -1 if the request can t give data
     */
    private int filterInsertData(FormResponseFilter filter , DAOUtil daoUtil )
    {
        if( filter.containsListIdForm() && filter.getListIdForm().isEmpty() )
        {
            return -1;
        }

        int nIndex = 0;

        if ( filter.containsListIdForm() )
        {
            for ( Integer idForm : filter.getListIdForm() ) {
                daoUtil.setInt(++nIndex, idForm);
            }
        }

        if ( filter.containsFromSave() )
        {
            daoUtil.setBoolean(++nIndex, filter.isFromSave());
        }

        if ( filter.containsAfterDateUpdate() )
        {
            daoUtil.setTimestamp(++nIndex, filter.getAfterDateUpdate());
        }

        return nIndex;
    }

    /**
     * 
     * @param daoUtil
     *            The daoutil
     * @return The populated FormResponse object
     */
    private FormResponse dataToObject( DAOUtil daoUtil )
    {
        FormResponse formResponse = new FormResponse( );
        formResponse.setId( daoUtil.getInt( "id_response" ) );
        formResponse.setFormId( daoUtil.getInt( "id_form" ) );
        formResponse.setGuid( daoUtil.getString( "guid" ) );
        formResponse.setFromSave( daoUtil.getBoolean( "from_save" ) );
        formResponse.setStatus( daoUtil.getInt( "status" ) );
        formResponse.setRole( daoUtil.getString( "role" ) );
        formResponse.setAdmin( daoUtil.getString( "admin" ) );

        Timestamp timestampCreationDate = daoUtil.getTimestamp( "creation_date" );
        formResponse.setDateCreation( timestampCreationDate );
        formResponse.setUpdateStatus( daoUtil.getTimestamp( "update_date_status" ) );
        try
        {
            formResponse.setUpdate( daoUtil.getTimestamp( "update_date" ) );
        }
        catch( AppException exception )
        {
            LOGGER.error( "The update date of the form response {} is not valid, its creation date is used", formResponse.getId( ) );

            formResponse.setUpdate( timestampCreationDate );
        }

        return formResponse;
    }
}
