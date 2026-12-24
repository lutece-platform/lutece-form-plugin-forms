/*
 * Copyright (c) 2002-2026, City of Paris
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
package fr.paris.lutece.plugins.forms.web.form;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;

import fr.paris.lutece.plugins.forms.business.form.panel.FormPanel;
import fr.paris.lutece.plugins.forms.business.form.panel.FormPanelFactory;
import fr.paris.lutece.plugins.forms.business.form.panel.configuration.FormPanelConfiguration;
import fr.paris.lutece.plugins.forms.business.form.panel.configuration.IFormPanelConfiguration;
import fr.paris.lutece.plugins.forms.util.FormsConstants;
import fr.paris.lutece.plugins.forms.web.form.panel.display.IFormPanelDisplay;
import fr.paris.lutece.test.mocks.MockHttpServletRequest;

/**
 * The panels of the list of the responses come in the order of the CDI discovery: the panel opened by default and the order of the tabs follow the
 * configured position of the panels, not this order
 */
public class FormDisplayFactoryPanelOrderTest
{
    private static final String CODE_FORMS = "forms";
    private static final String CODE_UNITTREE = "forms-unittree";

    /**
     * Without a selected panel, the panel of the first position is opened, even when CDI gives another one first
     */
    @Test
    public void testPanelOfFirstPositionOpenedByDefault( )
    {
        List<IFormPanelDisplay> listDisplay = FormDisplayFactory.createFormPanelDisplayList( new MockHttpServletRequest( ),
                panels( panel( CODE_UNITTREE, 2 ), panel( CODE_FORMS, 1 ) ), null );

        assertEquals( List.of( CODE_FORMS, CODE_UNITTREE ), codes( listDisplay ) );
        assertEquals( List.of( CODE_FORMS ), activeCodes( listDisplay ) );
    }

    /**
     * A selected panel is still the one opened
     */
    @Test
    public void testSelectedPanelOpened( )
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.addParameter( FormsConstants.PARAMETER_SELECTED_PANEL, CODE_UNITTREE );

        List<IFormPanelDisplay> listDisplay = FormDisplayFactory.createFormPanelDisplayList( request,
                panels( panel( CODE_FORMS, 1 ), panel( CODE_UNITTREE, 2 ) ), null );

        assertEquals( List.of( CODE_UNITTREE ), activeCodes( listDisplay ) );
    }

    /**
     * Panels configured at the same position keep one order, whatever the order of the CDI discovery
     */
    @Test
    public void testPanelsOfSamePositionInStableOrder( )
    {
        List<IFormPanelDisplay> listOneOrder = FormDisplayFactory.createFormPanelDisplayList( new MockHttpServletRequest( ),
                panels( panel( CODE_UNITTREE, 1 ), panel( CODE_FORMS, 1 ) ), null );
        List<IFormPanelDisplay> listOtherOrder = FormDisplayFactory.createFormPanelDisplayList( new MockHttpServletRequest( ),
                panels( panel( CODE_FORMS, 1 ), panel( CODE_UNITTREE, 1 ) ), null );

        assertEquals( List.of( CODE_FORMS, CODE_UNITTREE ), codes( listOneOrder ) );
        assertEquals( codes( listOneOrder ), codes( listOtherOrder ) );
        assertEquals( List.of( CODE_FORMS ), activeCodes( listOneOrder ) );
        assertEquals( List.of( CODE_FORMS ), activeCodes( listOtherOrder ) );
    }

    private static IFormPanelConfiguration panel( String strTechnicalCode, int nPosition )
    {
        return new FormPanelConfiguration( strTechnicalCode, nPosition, strTechnicalCode, List.of( ) );
    }

    private static List<FormPanel> panels( IFormPanelConfiguration... configurations )
    {
        return new FormPanelFactory( List.of( configurations ) ).buildFormPanelList( );
    }

    private static List<String> codes( List<IFormPanelDisplay> listDisplay )
    {
        return listDisplay.stream( ).map( IFormPanelDisplay::getTechnicalCode ).collect( Collectors.toList( ) );
    }

    private static List<String> activeCodes( List<IFormPanelDisplay> listDisplay )
    {
        return listDisplay.stream( ).filter( IFormPanelDisplay::isActive ).map( IFormPanelDisplay::getTechnicalCode ).collect( Collectors.toList( ) );
    }
}
