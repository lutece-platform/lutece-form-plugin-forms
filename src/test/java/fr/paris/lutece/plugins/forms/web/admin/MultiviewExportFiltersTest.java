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
package fr.paris.lutece.plugins.forms.web.admin;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import fr.paris.lutece.plugins.forms.business.form.FormParameters;
import fr.paris.lutece.plugins.forms.business.form.filter.FormFilter;
import fr.paris.lutece.plugins.forms.business.form.filter.FormFilterForms;
import fr.paris.lutece.plugins.forms.util.FormMultiviewFormsNameConstants;
import fr.paris.lutece.plugins.forms.web.form.filter.display.IFormFilterDisplay;
import fr.paris.lutece.plugins.forms.web.form.filter.display.impl.AbstractFormFilterDisplay;
import fr.paris.lutece.plugins.forms.web.form.filter.display.impl.FormFilterDisplayForms;
import fr.paris.lutece.plugins.forms.web.form.filter.display.impl.FormFilterDisplayWorkflowState;
import fr.paris.lutece.test.LuteceTestCase;

/**
 * The export of the multiview gets a copy of the filters taken when the rights are checked, restricted to the checked form
 */
public class MultiviewExportFiltersTest extends LuteceTestCase
{
    private static final int CHECKED_FORM = 1;
    private static final String OTHER_FORM = "2";

    @Test
    public void testFormFilterIsTheCheckedForm( )
    {
        IFormFilterDisplay formsDisplay = display( new FormFilterDisplayForms( ), new FormFilterForms( ), FormMultiviewFormsNameConstants.FILTER_ID_FORM,
                OTHER_FORM );

        List<FormFilter> listCopy = MultiviewFormsJspBean.freezeFilters( List.of( formsDisplay ), CHECKED_FORM );

        assertEquals( String.valueOf( CHECKED_FORM ),
                listCopy.get( 0 ).getFormParameters( ).getFormParametersMap( ).get( FormMultiviewFormsNameConstants.FILTER_ID_FORM ) );
        assertEquals( CHECKED_FORM, ( (FormFilterForms) listCopy.get( 0 ) ).getSelectedIdForm( ).intValue( ) );
    }

    @Test
    public void testLaterChangeOfTheSessionDoesNotChangeTheCopy( )
    {
        IFormFilterDisplay formsDisplay = display( new FormFilterDisplayForms( ), new FormFilterForms( ), FormMultiviewFormsNameConstants.FILTER_ID_FORM,
                String.valueOf( CHECKED_FORM ) );
        IFormFilterDisplay stateDisplay = display( new FormFilterDisplayWorkflowState( ), new FormFilter( ), "id_state", "5" );

        List<FormFilter> listCopy = MultiviewFormsJspBean.freezeFilters( List.of( formsDisplay, stateDisplay ), CHECKED_FORM );

        // the session changes its filters after the check: new parameters, or the same map modified
        formsDisplay.getFormFilter( ).setFormParameters( parameters( FormMultiviewFormsNameConstants.FILTER_ID_FORM, OTHER_FORM ) );
        stateDisplay.getFormFilter( ).getFormParameters( ).getFormParametersMap( ).put( "id_state", "6" );

        assertEquals( String.valueOf( CHECKED_FORM ),
                listCopy.get( 0 ).getFormParameters( ).getFormParametersMap( ).get( FormMultiviewFormsNameConstants.FILTER_ID_FORM ) );
        assertEquals( "5", listCopy.get( 1 ).getFormParameters( ).getFormParametersMap( ).get( "id_state" ) );
    }

    private static IFormFilterDisplay display( AbstractFormFilterDisplay display, FormFilter formFilter, String strKey, String strValue )
    {
        formFilter.setFormParameters( parameters( strKey, strValue ) );
        display.setFormFilter( formFilter );

        return display;
    }

    private static FormParameters parameters( String strKey, String strValue )
    {
        Map<String, Object> map = new LinkedHashMap<>( );
        map.put( strKey, strValue );
        FormParameters formParameters = new FormParameters( );
        formParameters.setFormParametersMap( map );

        return formParameters;
    }
}
