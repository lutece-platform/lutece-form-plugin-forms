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
package fr.paris.lutece.plugins.forms.validation;

import fr.paris.lutece.portal.service.util.RepeatedErrorLog;
import java.util.List;
import java.util.Locale;

import org.apache.commons.lang3.StringUtils;

import fr.paris.lutece.plugins.forms.business.Control;
import fr.paris.lutece.plugins.forms.business.ControlType;
import fr.paris.lutece.plugins.forms.business.FormQuestionResponse;
import fr.paris.lutece.portal.service.i18n.I18nService;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

public abstract class AbstractValidator implements IValidator
{
    private static final Logger LOGGER = LogManager.getLogger( );
    /** The controls that are not valid: counted by control, as any visitor of the step can repeat the line */
    protected static final RepeatedErrorLog CONTROL_ERRORS = new RepeatedErrorLog( LOGGER );

    protected final String _strValidatorName;
    protected final String _strDisplayName;
    protected List<String> _listAvailableEntryType;
    protected Locale _locale;

    /**
     * Constructor of the AbstractValidator
     * 
     * @param strValidatorName
     *            The validator bean name
     * @param strValidatorDisplayName
     *            The validator display name
     * @param listAvailableEntryType
     *            The list of available entrytype
     */
    public AbstractValidator( String strValidatorName, String strValidatorDisplayName, List<String> listAvailableEntryType )
    {
        this( strValidatorName, strValidatorDisplayName, listAvailableEntryType, I18nService.getDefaultLocale( ) );
    }
    
    /**
     * Constructor of the AbstractValidator
     * 
     * @param strValidatorName
     *            The validator bean name
     * @param strValidatorDisplayName
     *            The validator display name
     * @param listAvailableEntryType
     *            The list of available entrytype
     * @param locale
     *            The locale
     */
    public AbstractValidator( String strValidatorName, String strValidatorDisplayName, List<String> listAvailableEntryType, Locale locale )
    {
        _strValidatorName = strValidatorName;
        _strDisplayName = I18nService.getLocalizedString( strValidatorDisplayName, locale );
        _listAvailableEntryType = listAvailableEntryType;
        _locale = locale;
    }

    @Override
    public boolean validate( List<FormQuestionResponse> formQuestionResponse, Control control )
    {

        for ( FormQuestionResponse questionResponse : formQuestionResponse )
        {
        	if (ControlType.TRANSITION.getLabel().equals(control.getControlType()))
        	{
        		if ( !validate( questionResponse, control ) )
                {

                    return false;
                }
        	}
        	else
        	{
                if ( control.getListIdQuestion() != null
                        && control.getListIdQuestion().contains( questionResponse.getQuestion( ).getId( ) )
                        && !validate( questionResponse, control ) )
                {

                    return false;
                }
        	}
        }

        return true;
    }

    @Override
    public String getValidatorBeanName( )
    {

        return _strValidatorName;
    }

    @Override
    public String getValidatorDisplayName( )
    {

        return _strDisplayName;
    }

    @Override
    public String getDisplayHtml( Control control )
    {

        return StringUtils.EMPTY;
    }

    @Override
    public List<String> getListAvailableEntryType( )
    {

        return _listAvailableEntryType;
    }

    @Override
    public String getJavascriptValidation( )
    {

        return StringUtils.EMPTY;
    }

    @Override
    public String getJavascriptControlValue( Control control )
    {

        return StringUtils.EMPTY;
    }
    
    /**
     * Get locale
     * 
     * @return The Locale
     */
    protected Locale getLocale( )
    {
        return _locale;
    }

    /**
     * Counts the answers of a question: the responses holding a choice or a value. A question with several choices (check boxes) gives one
     * empty response when nothing is ticked: it is not an answer.
     *
     * @param questionResponse
     *            the response of the question
     * @return the number of answers
     */
    protected static int countAnswers( FormQuestionResponse questionResponse )
    {
        return (int) questionResponse.getEntryResponse( ).stream( )
                .filter( response -> ( response.getField( ) != null ) || StringUtils.isNotBlank( response.getResponseValue( ) ) ).count( );
    }

    /**
     * Retourne la valeur entiere portee par le controle.
     *
     * <p>La valeur peut etre absente ou non numerique lorsque le controle a ete enregistre sans
     * validateur confirme. Dans ce cas aucune regle n'est applicable : la methode renvoie une valeur
     * negative plutot que de laisser remonter une exception qui se traduirait par une erreur technique
     * en front-office.</p>
     *
     * @param control
     *            le controle portant la valeur du validateur
     * @return la valeur entiere du controle, ou {@code -1} si le controle n'en porte aucune d'exploitable
     */
    protected int getControlValueAsInt( Control control )
    {
        if ( StringUtils.isEmpty( control.getValue( ) ) )
        {
            logInvalidControl( control, "has no value" );
            return -1;
        }

        try
        {
            return Integer.parseInt( control.getValue( ) );
        }
        catch( NumberFormatException e )
        {
            logInvalidControl( control, "has a value that is not a number" );
            return -1;
        }
    }

    /**
     * Logs a control whose configuration is not valid: every answer is refused until an administrator corrects it
     *
     * @param control
     *            the control
     * @param strReason
     *            what is wrong
     */
    protected static void logInvalidControl( Control control, String strReason )
    {
        CONTROL_ERRORS.warnWithoutException( String.valueOf( control.getId( ) ),
                "Forms - The control " + control.getId( ) + " " + strReason + " : validation refused, the control is to be corrected in the form" );
    }
}
