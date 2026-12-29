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
package fr.paris.lutece.plugins.forms.web.entrytype;

import fr.paris.lutece.portal.service.util.RepeatedErrorLog;
import org.apache.logging.log4j.LogManager;
import jakarta.enterprise.inject.spi.CDI;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;
import jakarta.servlet.http.HttpServletRequest;

import org.apache.commons.lang3.StringUtils;

import fr.paris.lutece.plugins.forms.business.Control;
import fr.paris.lutece.plugins.forms.business.ControlHome;
import fr.paris.lutece.plugins.forms.business.ControlType;
import fr.paris.lutece.plugins.forms.business.FormQuestionResponse;
import fr.paris.lutece.plugins.forms.business.FormQuestionResponseHome;
import fr.paris.lutece.plugins.forms.business.Question;
import fr.paris.lutece.plugins.forms.service.EntryServiceManager;
import fr.paris.lutece.plugins.forms.util.FormsConstants;
import fr.paris.lutece.plugins.forms.service.entrytype.IResponseComparator;
import fr.paris.lutece.plugins.forms.validation.IValidator;
import fr.paris.lutece.plugins.genericattributes.business.Entry;
import fr.paris.lutece.plugins.genericattributes.business.GenericAttributeError;
import fr.paris.lutece.plugins.genericattributes.business.Response;
import fr.paris.lutece.plugins.genericattributes.service.entrytype.EntryTypeServiceManager;
import fr.paris.lutece.plugins.genericattributes.service.entrytype.IEntryTypeService;
import fr.paris.lutece.portal.service.i18n.I18nService;

/**
 * 
 * Default entry data service
 *
 */
public class EntryTypeDefaultDataService implements IEntryDataService
{
    private static final RepeatedErrorLog FILES_WITHOUT_CONTENT = new RepeatedErrorLog( LogManager.getLogger( ) );
    private String _strEntryServiceName = StringUtils.EMPTY;

    /**
     * Constructor
     * 
     * @param strEntryServiceName
     *            the service name
     */
    public EntryTypeDefaultDataService( String strEntryServiceName )
    {
        _strEntryServiceName = strEntryServiceName;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String getDataServiceName( )
    {
        return _strEntryServiceName;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void save( FormQuestionResponse questionResponse )
    {
        FormQuestionResponse responseSaved = null;

        if ( questionResponse.getId() != FormQuestionResponse.CONSTANT_ID_NEW_RESPONSE )
        {
            responseSaved = FormQuestionResponseHome.findByPrimaryKey( questionResponse.getId( ) );
        }

        if ( responseSaved == null )
        {
            FormQuestionResponseHome.create( questionResponse );
        }
        else
        {
            FormQuestionResponseHome.update( questionResponse );
        }

    }

    /**
     * {@inheritDoc}
     */
    @Override
    public FormQuestionResponse createResponseFromRequest( Question question, HttpServletRequest request, boolean bValidateQuestion )
    {
        FormQuestionResponse formQuestionResponse = createResponseFor( question );

        GenericAttributeError error = EntryTypeServiceManager.getEntryTypeService( question.getEntry( ) ).getResponseData( question.getEntry( ), request,
                formQuestionResponse.getEntryResponse( ), request.getLocale( ) );
        // The refusal of the entry type is kept with the response, displayed or not: the save of the response checks it. A missing mandatory
        // value is not kept here, the save checks it by itself (a step may be left incomplete while navigating)
        formQuestionResponse.setEntryTypeError( ( error != null && !error.isMandatoryError( ) ) ? error : null );

        if ( bValidateQuestion )
        {
            formQuestionResponse.setError( error );
            if (error == null)
            {
	            List<Control> listControl = ControlHome.getControlByQuestionAndType( question.getId( ), ControlType.VALIDATION.getLabel( ) );
	            GenericAttributeError errorControl = findControlError( formQuestionResponse, listControl,
	                    strValidatorName -> CDI.current( ).select( EntryServiceManager.class ).get( ).getValidator( strValidatorName ) );
	            if ( errorControl != null )
	            {
	                formQuestionResponse.setError( errorControl );
	            }
            }
        }
        else
        {
            // A response may be saved incomplete - that is the point of a backup or a step navigation - so the
            // error is dropped here. A file whose content is missing is the one thing that cannot be kept : it
            // would be stored as a file that can never be downloaded, and nothing would tell it afterwards. The
            // error is rebuilt rather than reused : getResponseData may have returned null even for such a file.
            boolean bWithoutContent = hasFileWithoutContent( formQuestionResponse );
            if ( bWithoutContent )
            {
                FILES_WITHOUT_CONTENT.warnWithoutException( String.valueOf( question.getId( ) ), "Question " + question.getId( ) + " of the step " + question.getIdStep( )
                        + ": an uploaded file has no content, the answer is refused" );
            }
            formQuestionResponse.setError( bWithoutContent ? buildFileWithoutContentError( question, error, request.getLocale( ) ) : null );
        }

        return formQuestionResponse;
    }


    /**
     * Gives the error of the first validation control a response does not pass. A control checked only on save (e.g. "unique value") is not
     * answered here: the caller plays it in the back office only, the front office plays it when the response is saved, behind the token and
     * the captchas
     *
     * @param formQuestionResponse
     *            the response
     * @param listControl
     *            the validation controls of the question
     * @param validators
     *            gives the validator of a control by its name
     * @return the error, or null if the response passes the controls
     */
    // package visibility for testing
    static GenericAttributeError findControlError( FormQuestionResponse formQuestionResponse, List<Control> listControl,
            Function<String, IValidator> validators )
    {
        for ( Control control : listControl )
        {
            IValidator validator = validators.apply( control.getValidatorName( ) );
            if ( validator == null || validator.isCheckedOnSaveOnly( ) )
            {
                continue;
            }
            if ( !validator.validate( formQuestionResponse, control ) )
            {
                GenericAttributeError error = new GenericAttributeError( );
                error.setIsDisplayableError( true );
                error.setErrorMessage( control.getErrorMessage( ) );
                return error;
            }
        }

        return null;
    }

    /**
     * Tells whether a response carries a file whose content is missing.
     *
     * The entry types building a response from an uploaded file only create the physical file when the file passed the validation. Such a response must never be
     * stored : the file would show its name and its size, with a download link pointing at nothing.
     *
     * @param formQuestionResponse
     *            the form question response to check
     * @return true if one of the responses carries a file without content
     */
    // package visibility for testing
    boolean hasFileWithoutContent( FormQuestionResponse formQuestionResponse )
    {
        return formQuestionResponse.getEntryResponse( ).stream( ).anyMatch(
                response -> response.getFile( ) != null
                        && ( response.getFile( ).getPhysicalFile( ) == null || response.getFile( ).getPhysicalFile( ).getValue( ) == null ) );
    }

    /**
     * Builds the error to attach when a response carries a file without content.
     *
     * The error returned by getResponseData is reused when present, but it may be null even for a file without content (the underlying entry type may have
     * dropped it), so a displayable error is created as a fallback : otherwise the response would be saved silently.
     *
     * @param question
     *            the question the response answers
     * @param existingError
     *            the error returned by getResponseData, possibly null
     * @param locale
     *            the locale used to localize the fallback message
     * @return a non-null displayable error
     */
    // package visibility for testing
    GenericAttributeError buildFileWithoutContentError( Question question, GenericAttributeError existingError, Locale locale )
    {
        if ( existingError != null )
        {
            return existingError;
        }

        GenericAttributeError error = new GenericAttributeError( );
        error.setMandatoryError( false );
        error.setIsDisplayableError( true );
        error.setTitleQuestion( question.getTitle( ) );
        error.setErrorMessage( I18nService.getLocalizedString( FormsConstants.MESSAGE_ERROR_SAVING_FORM_RESPONSE, locale ) );

        return error;
    }

    /**
     * Creates a form question response for the specified question
     * 
     * @param question
     *            the question
     * @return the created form question response
     */
    private FormQuestionResponse createResponseFor( Question question )
    {
        FormQuestionResponse formQuestionResponse = new FormQuestionResponse( );
        formQuestionResponse.setEntryResponse( new ArrayList<Response>( ) );
        formQuestionResponse.setQuestion( question );
        formQuestionResponse.setIdStep( question.getIdStep( ) );

        return formQuestionResponse;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean isResponseChanged( FormQuestionResponse responseReference, FormQuestionResponse responseNew )
    {
        if ( responseReference == null )
        {
            return responseNew != null;
        }

        if ( responseNew == null )
        {
            return true;
        }

        boolean bIsChanged = false;

        IEntryTypeService service = EntryTypeServiceManager.getEntryTypeService( responseReference.getQuestion( ).getEntry( ) );

        if ( service instanceof IResponseComparator )
        {
            bIsChanged = ( (IResponseComparator) service ).isResponseChanged( responseReference.getEntryResponse( ), responseNew.getEntryResponse( ) );
        }

        return bIsChanged;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<String> responseToStrings( FormQuestionResponse formQuestionResponse )
    {
        List<String> listResponseValue = new ArrayList<>( );
        Entry entry = formQuestionResponse.getQuestion( ).getEntry( );

        for ( Response response : formQuestionResponse.getEntryResponse( ) )
        {
            String strResponseValue = EntryTypeServiceManager.getEntryTypeService( entry ).getResponseValueForExport( entry, null, response,
                    I18nService.getDefaultLocale( ) );

            if ( strResponseValue != null )
            {
                listResponseValue.add( strResponseValue );
            }
        }

        return listResponseValue;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void questionRemoved( HttpServletRequest request, Question question )
    {
        // Nothing to do
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void questionMoved( HttpServletRequest request, Question question, int nNewIterationNumber )
    {
        // Nothing to do
    }

}
