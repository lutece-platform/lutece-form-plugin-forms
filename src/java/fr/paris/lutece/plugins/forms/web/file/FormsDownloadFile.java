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
package fr.paris.lutece.plugins.forms.web.file;

import fr.paris.lutece.portal.service.util.RepeatedErrorLog;
import java.io.IOException;
import java.io.OutputStream;

import jakarta.enterprise.inject.spi.CDI;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.apache.commons.lang3.math.NumberUtils;
import fr.paris.lutece.util.url.UrlItem;
import fr.paris.lutece.plugins.genericattributes.business.ResponseHome;
import fr.paris.lutece.plugins.genericattributes.business.Response;
import org.apache.commons.lang3.StringUtils;

import fr.paris.lutece.plugins.forms.business.FormQuestionResponse;
import fr.paris.lutece.plugins.forms.business.FormQuestionResponseHome;
import fr.paris.lutece.plugins.forms.business.FormResponse;
import fr.paris.lutece.plugins.forms.business.FormResponseHome;
import fr.paris.lutece.plugins.forms.service.FormService;
import fr.paris.lutece.plugins.forms.util.FormsConstants;
import fr.paris.lutece.plugins.forms.util.FormsResponseUtils;
import fr.paris.lutece.portal.business.file.File;
import fr.paris.lutece.portal.business.file.FileHome;
import fr.paris.lutece.portal.business.physicalfile.PhysicalFile;
import fr.paris.lutece.portal.business.physicalfile.PhysicalFileHome;
import fr.paris.lutece.portal.service.message.AdminMessage;
import fr.paris.lutece.portal.service.message.AdminMessageService;
import fr.paris.lutece.portal.service.message.SiteMessage;
import fr.paris.lutece.portal.service.message.SiteMessageException;
import fr.paris.lutece.portal.service.message.SiteMessageService;
import fr.paris.lutece.portal.service.security.SecurityService;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import fr.paris.lutece.portal.service.util.AppPathService;
import fr.paris.lutece.portal.web.constants.Messages;
import fr.paris.lutece.util.filesystem.FileSystemUtil;

/**
 * Class used to download a File for the plugin Forms
 */
public final class FormsDownloadFile
{
    private static final RepeatedErrorLog MISSING_FILES = new RepeatedErrorLog( LogManager.getLogger( ) );
    private static final Logger LOGGER = LogManager.getLogger( );

    // Messages
    private static final String JSP_DOWNLOAD_FILE = "jsp/admin/plugins/forms/FormsDownloadFile.jsp";
    private static final String MESSAGE_ERROR_DURING_DOWNLOAD_FILE = "forms.error.downloadFile";

    // Constants
    private static final int ID_FILE_INCORRECT = NumberUtils.INTEGER_MINUS_ONE;
    private static final int ID_RESPONSE_INCORRECT = NumberUtils.INTEGER_MINUS_ONE;

    /**
     * Private constructor
     */
    private FormsDownloadFile( )
    {

    }

    /**
     * Gives the back office URL that downloads the file of a response (used by the exports): {@code jsp/admin/plugins/forms/FormsDownloadFile.jsp}
     * with the ids of the file and of the response, checked by {@link #doDownloadFile(HttpServletRequest, HttpServletResponse)}
     * 
     * @param nIdResponse
     *            the id of the response (genericattributes) holding the file
     * @param strBaseUrl
     *            the base URL of the application
     * @return the URL
     */
    public static String getDownloadFileUrl( int nIdResponse, String strBaseUrl )
    {
        UrlItem url = new UrlItem( StringUtils.defaultString( strBaseUrl ) + JSP_DOWNLOAD_FILE );
        Response response = ResponseHome.findByPrimaryKey( nIdResponse );
        if ( response != null && response.getFile( ) != null )
        {
            url.addParameter( FormsConstants.PARAMETER_ID_FILE, response.getFile( ).getIdFile( ) );
        }
        url.addParameter( FormsConstants.PARAMETER_ID_RESPONSE, nIdResponse );

        return url.getUrl( );
    }

    /**
     * Writes the file of a response in the HttpServletResponse for the back office, or redirects to the error message when it is not written
     * 
     * @param request
     *            The HttpServletRequest to use to retrieve the parameter values from
     * @param response
     *            The HttpServletResponse to set the file to download
     * @throws IOException
     *             if the redirection fails
     */
    public static void downloadFileOrRedirect( HttpServletRequest request, HttpServletResponse response ) throws IOException
    {
        String strResult = doDownloadFile( request, response );
        if ( !response.isCommitted( ) )
        {
            response.sendRedirect( strResult );
        }
    }

    /**
     * Write in the HttpServletResponse the file to download
     * 
     * @param request
     *            The HttpServletRequest to use to retrieve the parameter values from
     * @param response
     *            The HttpServletResponse to set the file to download
     * @return an error message if an error occurred during the download of the File
     */
    public static String doDownloadFile( HttpServletRequest request, HttpServletResponse response )
    {
        int nIdFile = NumberUtils.toInt( request.getParameter( FormsConstants.PARAMETER_ID_FILE ), ID_FILE_INCORRECT );
        int nIdResponse = NumberUtils.toInt( request.getParameter( FormsConstants.PARAMETER_ID_RESPONSE ), ID_RESPONSE_INCORRECT );

        FormService formService = CDI.current( ).select( FormService.class ).get( );
        if ( !formService.isFileAccessAuthorized( request, nIdResponse, nIdFile ) )
        {
            return AdminMessageService.getMessageUrl( request, Messages.USER_ACCESS_DENIED, AdminMessage.TYPE_STOP );
        }
        if ( !addFileContentToResponse( response, nIdFile ) )
        {
            warnMissingFile( nIdFile, nIdResponse );
        }
        return AdminMessageService.getMessageUrl( request, MESSAGE_ERROR_DURING_DOWNLOAD_FILE, AdminMessage.TYPE_STOP );
    }
    
    /**
     * Write in the HttpServletResponse the file to download.
     * This service is only used for FO requests
     * 
     * @param request
     *            The HttpServletRequest to use to retrieve the parameter values from
     * @param response
     *            The HttpServletResponse to set the file to download
     */
    public static void doDownloadFileFO( HttpServletRequest request, HttpServletResponse response )
    {
        int nIdFile = NumberUtils.toInt( request.getParameter( FormsConstants.PARAMETER_ID_FILE ), ID_FILE_INCORRECT );
        int nIdFormQuestionResponse = NumberUtils.toInt( request.getParameter( FormsConstants.PARAMETER_ID_FORM_QUESTION_REPONSE), ID_RESPONSE_INCORRECT );
        
        FormQuestionResponse formQuestionResponse= ( nIdFormQuestionResponse != ID_FILE_INCORRECT)?FormQuestionResponseHome.findByPrimaryKey(nIdFormQuestionResponse):null;
        
        if( formQuestionResponse != null && nIdFile != ID_FILE_INCORRECT ) 
        {
	        FormResponse formResponse= FormResponseHome.findUncompleteByPrimaryKey(formQuestionResponse.getIdFormResponse( ));
	      
	        if( formQuestionResponse.getEntryResponse().stream().anyMatch(resp -> resp.getFile() != null && resp.getFile().getIdFile() == nIdFile )
	        	&& ((formResponse!= null && formResponse.isPublished() && formQuestionResponse.getQuestion().isPublished( ))
	        	|| FormsResponseUtils.isAuthorized(formResponse, SecurityService.getInstance( ).getRegisteredUser( request ) ) 
	        	))        
	        { 
                if ( addFileContentToResponse( response, nIdFile ) )
                {
                    return;
                }
                warnMissingFile( nIdFile, formQuestionResponse.getIdFormResponse( ) );
	        }  
        }
        redirectToDownloadError( request, response );
    }

    /**
     * Tells that the content of a file of a response is lost. The repeated errors are counted together: the id comes from the request
     *
     * @param nIdFile
     *            the id of the file, already checked: it is a file of the response
     * @param nIdFormResponse
     *            the id of the form response
     */
    private static void warnMissingFile( int nIdFile, int nIdFormResponse )
    {
        MISSING_FILES.warnWithoutException( "missing", "The file " + nIdFile + " of the form response " + nIdFormResponse + " has no content: it cannot be downloaded" );
    }

    /**
     * Redirect the FO user to a site message telling that the file can not be downloaded
     * 
     * @param request
     *            The HttpServletRequest
     * @param response
     *            The HttpServletResponse
     */
    private static void redirectToDownloadError( HttpServletRequest request, HttpServletResponse response )
    {
        try
        {
            SiteMessageService.setMessage( request, MESSAGE_ERROR_DURING_DOWNLOAD_FILE, SiteMessage.TYPE_STOP );
        }
        catch( SiteMessageException e )
        {
            try
            {
                response.sendRedirect( AppPathService.getSiteMessageUrl( request ) );
            }
            catch( IOException ex )
            {
                LOGGER.debug( "The visitor left before the redirection", ex );
            }
        }
    }
    /**
     * Add the information of the given File with the content of its PhysicalFile to the HttpServletResponse
     * 
     * @param response
     *            The httpServletResponse on which to add the content of the PhysicalFile
     * @param nIdFile the id file
     * @return true if the file content has been added to the response
     */
    private static boolean addFileContentToResponse( HttpServletResponse response, int nIdFile ) {
    	
    	PhysicalFile physicalFile = null;
        File file = FileHome.findByPrimaryKey( nIdFile );
        if ( file != null && file.getPhysicalFile( ) != null )
        {
            physicalFile = PhysicalFileHome.findByPrimaryKey( file.getPhysicalFile( ).getIdPhysicalFile( ) );
        }

        if ( physicalFile != null )
        {
            addFileContentToResponse( response, file, physicalFile );
            return true;
        }
        return false;
    }
    /**
     * Add the information of the given File with the content of its PhysicalFile to the HttpServletResponse
     * 
     * @param response
     *            The httpServletResponse on which to add the content of the PhysicalFile
     * @param file
     *            The File with the information to set in the HttpServletResponse
     * @param physicalFile
     *            The content of the given File to set in the HttpServletResponse
     */
    private static void addFileContentToResponse( HttpServletResponse response, File file, PhysicalFile physicalFile )
    {
        try
        {
            byte [ ] byteFileOutPut = physicalFile.getValue( );
            addHeaderResponse( response, file.getTitle( ) );

            String strMimeType = file.getMimeType( );
            if ( strMimeType == null )
            {
                strMimeType = FileSystemUtil.getMIMEType( file.getTitle( ) );
            }

            response.setContentType( strMimeType );
            response.setContentLength( byteFileOutPut.length );

            try ( OutputStream outputStream = response.getOutputStream( ) )
            {
                outputStream.write( byteFileOutPut );
            }
        }
        catch( IOException e )
        {
            // the visitor left before the end of the file
            LOGGER.debug( "A file of a form response was not sent to its end", e );
        }
    }

    /**
     * Write the Http header in the response
     *
     * @param response
     *            The HttpServletResponse to modify
     * @param strFileName
     *            The name of the file who must be insert in the HttpServletResponse
     */
    private static void addHeaderResponse( HttpServletResponse response, String strFileName )
    {
        response.setHeader( "Content-Disposition", "attachment ;filename=\"" + strFileName + "\"" );
        response.setHeader( "Pragma", "public" );
        response.setHeader( "Expires", "0" );
        response.setHeader( "Cache-Control", "must-revalidate,post-check=0,pre-check=0" );
    }
}
