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
package fr.paris.lutece.plugins.forms.web.admin;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.junit.jupiter.api.Test;

import fr.paris.lutece.plugins.forms.business.Form;
import fr.paris.lutece.portal.service.template.AppTemplateService;
import fr.paris.lutece.portal.util.mvc.utils.MVCMessage;
import fr.paris.lutece.test.LuteceTestCase;
import fr.paris.lutece.util.ErrorMessage;

/**
 * The page where an administrator fills a response shows the errors of the action: without them, a draft that is not saved looks saved
 */
public class StepViewErrorTest extends LuteceTestCase
{
    private static final String TEMPLATE = "/admin/plugins/forms/step_view.html";
    private static final String ERROR = "The draft is not saved";

    private static String render( List<ErrorMessage> listErrors )
    {
        Form form = new Form( );
        form.setId( 1 );
        form.setTitle( "A form" );
        Map<String, Object> model = new HashMap<>( );
        model.put( "form", form );
        if ( listErrors != null )
        {
            model.put( "errors", listErrors );
        }
        return AppTemplateService.getTemplate( TEMPLATE, Locale.ENGLISH, model ).getHtml( );
    }

    @Test
    public void testErrorIsShown( )
    {
        assertTrue( render( List.of( new MVCMessage( ERROR ) ) ).contains( ERROR ) );
    }

    @Test
    public void testNoErrorNoAlert( )
    {
        assertFalse( render( null ).contains( "messages_errors_div" ) );
        assertFalse( render( List.of( ) ).contains( "messages_errors_div" ) );
    }
}
