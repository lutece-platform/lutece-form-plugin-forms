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

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Locale;

import jakarta.servlet.http.HttpServletRequest;

import org.apache.commons.collections.CollectionUtils;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.math.NumberUtils;

import fr.paris.lutece.api.user.User;
import fr.paris.lutece.plugins.forms.business.Form;
import fr.paris.lutece.plugins.forms.business.FormHome;
import fr.paris.lutece.plugins.forms.service.FormsResourceIdService;
import fr.paris.lutece.plugins.forms.util.FormMultiviewFormsNameConstants;
import fr.paris.lutece.plugins.forms.util.ReferenceListFactory;
import fr.paris.lutece.portal.business.user.AdminUser;
import fr.paris.lutece.portal.service.admin.AdminUserService;
import fr.paris.lutece.portal.service.rbac.RBACService;
import fr.paris.lutece.portal.service.template.AppTemplateService;
import fr.paris.lutece.portal.service.workgroup.AdminWorkgroupService;
import fr.paris.lutece.util.ReferenceList;
import fr.paris.lutece.util.html.HtmlTemplate;

/**
 * Implementation of the IFormFilterDisplay interface for the filter on form
 */
public class FormFilterDisplayForms extends AbstractFormFilterDisplay
{
    // Templates
    private static final String FORM_FORMS_FILTER_TEMPLATE_NAME = "admin/plugins/forms/multiview/filter/record_form_filter.html";
    private static final String FORM_FORMS_FILTER_UNIQUE_TEMPLATE_NAME = "admin/plugins/forms/multiview/filter/record_form_filter_unique.html";

    // Constants
    private static final String FORM_CODE_ATTRIBUTE = "id";
    private static final String FORM_NAME_ATTRIBUTE = "title";
    public static final String DEFAULT_ID_FORM = "-1";
    private static final int NOT_AN_INTEGER = Integer.MIN_VALUE;

    /**
     * {@inheritDoc}
     */
    @Override
    public String getBaseTemplate( )
    {
        return FORM_FORMS_FILTER_TEMPLATE_NAME;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String getParameterName( )
    {
        return FormMultiviewFormsNameConstants.PARAMETER_ID_FORM;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Map<String, Object> getFilterDisplayMapValues( HttpServletRequest request )
    {
        String strIdFormValue = DEFAULT_ID_FORM;
        Map<String, Object> mapFilterNameValues = new LinkedHashMap<>( );

        String strIdForm = request.getParameter( FormMultiviewFormsNameConstants.PARAMETER_ID_FORM );
        if ( StringUtils.isNotBlank( strIdForm ) && !DEFAULT_ID_FORM.equals( strIdForm.trim( ) ) )
        {
            // The value is kept in session: a value that is not an integer is ignored (no filter on the form)
            int nIdForm = NumberUtils.toInt( strIdForm, NOT_AN_INTEGER );
            if ( nIdForm != NOT_AN_INTEGER )
            {
                strIdFormValue = String.valueOf( nIdForm );
                mapFilterNameValues.put( FormMultiviewFormsNameConstants.FILTER_ID_FORM, strIdFormValue );
            }
        }
        else
        {
            // No form chosen (no value, or the value of "all the forms"): when the user sees a single form, there is no list to choose it, so that
            // form is the filter; otherwise the export, which needs a chosen form, could never be requested
            String strSingleIdForm = getSingleFormId( getAuthorizedFormList( request ) );
            if ( strSingleIdForm != null )
            {
                mapFilterNameValues.put( FormMultiviewFormsNameConstants.FILTER_ID_FORM, strSingleIdForm );
                strIdFormValue = strSingleIdForm;
            }
        }

        setValue( strIdFormValue );

        return mapFilterNameValues;
    }

    /**
     * Gives the forms whose responses the user of the request can see
     *
     * @param request
     *            the request
     * @return the forms, after the default item of the list
     */
    ReferenceList getAuthorizedFormList( HttpServletRequest request )
    {
        return createReferenceList( AdminUserService.getAdminUser( request ) );
    }

    /**
     * Gives the id of the only form of a list of forms
     *
     * @param refListForms
     *            the forms the user can see, after the default item of the list
     * @return the id of the form when the list holds a single form, otherwise {@code null}
     */
    static String getSingleFormId( ReferenceList refListForms )
    {
        if ( refListForms != null && refListForms.size( ) == 2 )
        {
            String strIdForm = refListForms.get( 1 ).getCode( );
            if ( StringUtils.isNotBlank( strIdForm ) && !DEFAULT_ID_FORM.equals( strIdForm ) )
            {
                return strIdForm;
            }
        }

        return null;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void buildTemplate(HttpServletRequest request, Locale locale)
    {
        AdminUser user = AdminUserService.getAdminUser( request );
        ReferenceList refListForms = createReferenceList( user );
        String strTemplateResult = StringUtils.EMPTY;

        if ( refListForms.size( ) == 2 )
        {
            Map<String, Object> model = new LinkedHashMap<>( );
            model.put( FormMultiviewFormsNameConstants.PARAMETER_PREVIOUS_ID_FORM, refListForms.get( 0 ).getCode( ) );
            HtmlTemplate htmlTemplate = AppTemplateService.getTemplate( FORM_FORMS_FILTER_UNIQUE_TEMPLATE_NAME, locale, model );
            if ( htmlTemplate != null )
            {
                strTemplateResult = htmlTemplate.getHtml( );
            }
        }
        else
            if ( refListForms.size( ) > 2 )
            {

                Map<String, Object> model = new LinkedHashMap<>( );
                model.put( MARK_FILTER_LIST, refListForms );
                model.put( MARK_FILTER_LIST_VALUE, getValue( ) );
                model.put( MARK_FILTER_NAME, FormMultiviewFormsNameConstants.PARAMETER_ID_FORM );
                model.put( MARK_FILTER_CONFIG, getFormFilter( ).getFormFilterConfiguration( ) );
                model.put( MARK_FILTER_LABEL, getFormFilter( ).getFormFilterConfiguration( ).getFormFilterLabel( locale ) );
                model.put( FormMultiviewFormsNameConstants.PARAMETER_PREVIOUS_ID_FORM,
                        request.getParameter( FormMultiviewFormsNameConstants.PARAMETER_ID_FORM ) );

                HtmlTemplate htmlTemplate = AppTemplateService.getTemplate( getBaseTemplate( ), locale, model );
                if ( htmlTemplate != null )
                {
                    strTemplateResult = htmlTemplate.getHtml( );
                }

            }
        setTemplate( strTemplateResult );
    }

    /**
     * Create the ReferenceList of the Forms on which we can filter
     * 
     * @return the ReferenceList of Forms on which we can filter
     */
    private ReferenceList createReferenceList( AdminUser user )
    {
        List<Form> formList = getFormsList( );
        formList.removeIf( f -> !RBACService.isAuthorized( Form.RESOURCE_TYPE, String.valueOf( f.getId( ) ),
                FormsResourceIdService.PERMISSION_VIEW_FORM_RESPONSE, (User) user ) );

        // Only keep the Forms that are part of the user's Workgroup(s)
        List<Form> authorizedFormList = (List<Form>) AdminWorkgroupService.getAuthorizedCollection( formList, (User) user );

        ReferenceListFactory referenceListFactory = new ReferenceListFactory( authorizedFormList, FORM_CODE_ATTRIBUTE, FORM_NAME_ATTRIBUTE );

        return referenceListFactory.createReferenceList( );
    }

    /**
     * Return the list of all Form
     * 
     * @return the list of all Form
     */
    private List<Form> getFormsList( )
    {
        List<Form> listForm = FormHome.getFormList( );

        if ( !CollectionUtils.isEmpty( listForm ) )
        {
            listForm.sort( Comparator.comparing( Form::getTitle, Comparator.nullsLast( Comparator.naturalOrder( ) ) ) );
        }

        return listForm;
    }
}
