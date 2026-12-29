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

import fr.paris.lutece.plugins.forms.business.Control;
import fr.paris.lutece.plugins.forms.business.FormQuestionResponse;
import fr.paris.lutece.plugins.forms.util.FormsConstants;
import fr.paris.lutece.plugins.genericattributes.business.Response;
import fr.paris.lutece.portal.service.template.AppTemplateService;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import fr.paris.lutece.util.html.HtmlTemplate;

import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.math.NumberUtils;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public abstract class AbstractDayDistanceValidator extends AbstractValidator
{
    private static final Logger LOGGER = LogManager.getLogger( );
    private static final String TEMPLATE_DISPLAY_HTML = "/admin/plugins/forms/validators/day_distance_value_template.html";

    private static final String MARK_LABEL = "label_key";

    private static final String MARK_HELP = "help_key";

    /**
     * Constructor of the AbstractDayDistanceValidator
     *
     * @param strValidatorName
     *         The validator bean name
     * @param strValidatorDisplayName
     *         The validator display name
     * @param listAvailableEntryType
     *         The list of available entryType
     */
    protected AbstractDayDistanceValidator( String strValidatorName, String strValidatorDisplayName, List<String> listAvailableEntryType )
    {
        super( strValidatorName, strValidatorDisplayName, listAvailableEntryType );
    }

    @Override
    public String getDisplayHtml( Control control )
    {
        Map<String, Object> model = new HashMap<>( );
        model.put( FormsConstants.PARAMETER_CONTROL_VALUE, control.getValue( ) );
        model.put( MARK_LABEL, getLabelKey( ) );
        model.put( MARK_HELP, getHelpKey( ) );

        HtmlTemplate htmlTemplateQuestion = AppTemplateService.getTemplate( TEMPLATE_DISPLAY_HTML, _locale, model );

        return htmlTemplateQuestion.getHtml( );
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean isValidControlValue( String strValue )
    {
        return NumberUtils.toInt( strValue, -1 ) >= 0;
    }

    @Override
    public boolean validate( FormQuestionResponse questionResponse, Control control )
    {
        // An empty date is not controlled: a mandatory question is checked by its mandatory flag
        if ( questionResponse.getEntryResponse( ).isEmpty( ) )
        {
            return true;
        }

        Response response = questionResponse.getEntryResponse( ).get( 0 );

        if ( StringUtils.isBlank( response.getResponseValue( ) ) )
        {
            return true;
        }

        // The value of a date question is the date in milliseconds since the epoch
        long lDate = NumberUtils.toLong( response.getResponseValue( ), Long.MIN_VALUE );
        int nControlValue = NumberUtils.toInt( control.getValue( ), -1 );

        if ( nControlValue < 0 )
        {
            logInvalidControl( control, "has a number of days that is not valid" );

            return false;
        }

        if ( lDate == Long.MIN_VALUE )
        {
            LOGGER.debug( "Forms - Control {} : the answer is not a date", control.getId( ) );

            return false;
        }

        LocalDate date = Instant.ofEpochMilli( lDate ).atZone( ZoneId.systemDefault( ) ).toLocalDate( );

        return validateControl( nControlValue, date );
    }

    @Override
    public String getJavascriptControlValue( Control control )
    {
        return control.getValue( );
    }

    /**
     * Checks a date against the number of days of the control
     *
     * @param nControlValue
     *            the number of days of the control
     * @param date
     *            the date of the response
     * @return true if the date is valid
     */
    public abstract boolean validateControl( int nControlValue, LocalDate date );

    protected abstract String getLabelKey( );
    protected abstract String getHelpKey( );
}
