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
package fr.paris.lutece.plugins.forms.web.form.filter.display.impl;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

import jakarta.servlet.http.HttpServletRequest;

import fr.paris.lutece.portal.service.template.AppTemplateService;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import fr.paris.lutece.util.http.SecurityUtil;
import fr.paris.lutece.util.html.HtmlTemplate;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.apache.commons.lang3.StringUtils;

/**
 * Implementation of the IFormFilterDisplay interface for the filter which manage the period of creation of form response
 */
public class FormFilterDisplayFormResponseDate extends AbstractFormFilterDisplay
{
    private static final Logger LOGGER = LogManager.getLogger( );
    // Constants
    private static final String FROM = "_from";
    private static final String TO = "_to";
    private static final String FILTER_DATE_FORMAT = "dd/MM/yyyy";

    // Templates
    private static final String FORM_FILTER_DATE_TEMPLATE_NAME = "admin/plugins/forms/multiview/filter/date_filter.html";

    // Regex
    private static final String REGEX_DATE_FORMAT = "([0-9]{2}.[0-9]{2}.[0-9]{4}).([0-9]{2}.[0-9]{2}.[0-9]{4})";
    private static final String REGEX_SINGLE_DATE_FORMAT = "[0-9]{2}/[0-9]{2}/[0-9]{4}";

    /**
     * {@inheritDoc}
     */
    @Override
    public String getParameterName( )
    {
        return getFormFilter( ).getFormFilterConfiguration( ).getFormFilterName( );
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Map<String, Object> getFilterDisplayMapValues( HttpServletRequest request )
    {
        boolean bFormSelectionChanged = hasFormSelectionChanged( request );
        String strPeriodDate = bFormSelectionChanged ? null
                : request.getParameter( getFormFilter( ).getFormFilterConfiguration( ).getFormFilterName( ) );
        String strPeriodFrom = bFormSelectionChanged ? null
                : request.getParameter( getFormFilter( ).getFormFilterConfiguration( ).getFormFilterName( ) + FROM );
        String strPeriodTo = bFormSelectionChanged ? null
                : request.getParameter( getFormFilter( ).getFormFilterConfiguration( ).getFormFilterName( ) + TO );
        setValue( strPeriodDate );

        if( !StringUtils.isEmpty( strPeriodDate ) && StringUtils.isEmpty( strPeriodFrom ) && StringUtils.isEmpty( strPeriodTo ) )
        {
            String[] dateRange = extractRange( strPeriodDate );
            if( dateRange!=null )
            {
                strPeriodFrom = dateRange[0];
                strPeriodTo = dateRange[1];
            }
            else
            {
                // The value is kept in session: a period that is not a date range is ignored
                setValue( StringUtils.EMPTY );
            }
        }

        Map<String, Object> mapFilterNameValues = new LinkedHashMap<>( );
        if ( !StringUtils.isEmpty( strPeriodFrom ) && !StringUtils.isEmpty( strPeriodTo ) )
        {
            DateTimeFormatter formatter = DateTimeFormatter.ofPattern( FILTER_DATE_FORMAT );

            LocalDate dateFrom;
            LocalDate dateTo;
            try
            {
                dateFrom = LocalDate.parse( strPeriodFrom, formatter );
                dateTo = LocalDate.parse( strPeriodTo, formatter );
            }
            catch( DateTimeParseException e )
            {
                // The value is kept in session: a malformed date is ignored (no date filter)
                setValue( StringUtils.EMPTY );
                return mapFilterNameValues;
            }
            dateTo = dateTo.plusDays( 1 );
            DateTimeFormatter sqlFormatter = DateTimeFormatter.ofPattern( "yyyy-MM-dd" );

            mapFilterNameValues.put( getFormFilter( ).getFormFilterConfiguration( ).getFormFilterName( ) + FROM, dateFrom.format( sqlFormatter ) );
            mapFilterNameValues.put( getFormFilter( ).getFormFilterConfiguration( ).getFormFilterName( ) + TO, dateTo.format( sqlFormatter ) );
        }

        return mapFilterNameValues;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void buildTemplate(HttpServletRequest request, Locale locale)
    {
        String strTemplateResult = StringUtils.EMPTY;

        Map<String, Object> model = new LinkedHashMap<>( );
        model.put( MARK_FILTER_LIST_VALUE, getValue( ) );

        addDateRange( model );

        model.put( MARK_FILTER_CONFIG, getFormFilter( ).getFormFilterConfiguration( ) );
        model.put( MARK_FILTER_LABEL, getFormFilter( ).getFormFilterConfiguration( ).getFormFilterLabel( locale ) );
        HtmlTemplate htmlTemplate = AppTemplateService.getTemplate( getBaseTemplate( ), locale, model );
        if ( htmlTemplate != null )
        {
            strTemplateResult = htmlTemplate.getHtml( );
        }

        setTemplate( strTemplateResult );
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String getBaseTemplate( )
    {
        return FORM_FILTER_DATE_TEMPLATE_NAME;
    }

    /**
     * Add date range from ... to to the model
     * 
     * @param model
     *            The model
     */
    private void addDateRange( Map<String, Object> model )
    {
        String[] dateRange = extractRange(getValue( ));

        if( dateRange!=null )
        {
            model.put( MARK_FILTER_LIST_VALUE + FROM, dateRange[0] );
            model.put( MARK_FILTER_LIST_VALUE + TO, dateRange[1] );
        }
    }

    /**
     * extract ranges dates from value
     *
     * @param value dates range
     * @return index 0: start date, index 1: end date, null if the date range cannot be extracted.
     */
    private String[] extractRange( String value )
    {
        if ( StringUtils.isNotEmpty( value ) )
        {
            String strDateRange = value.replace( " ", "" );
            Matcher m = Pattern.compile( REGEX_DATE_FORMAT ).matcher( strDateRange );

            if ( m.find( ) )
            {
                return new String[] { m.group( 1 ), m.group( 2 ) };
            }
            if ( strDateRange.matches( REGEX_SINGLE_DATE_FORMAT ) )
            {
                // the calendar writes a period of one day as a single date
                return new String[] { strDateRange, strDateRange };
            }
            // The value comes from the request: this is not an error of the application
            LOGGER.debug( "The period of a date filter of the multiview is not a date range, it is ignored: {}", ( ) -> SecurityUtil.logForgingProtect( strDateRange ) );
        }
        return null;
    }


}
