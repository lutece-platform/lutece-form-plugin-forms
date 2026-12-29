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
package fr.paris.lutece.plugins.forms.service.provider;

import java.util.Map;

import org.junit.jupiter.api.Test;

import fr.paris.lutece.plugins.forms.business.Form;
import fr.paris.lutece.plugins.forms.business.FormHome;
import fr.paris.lutece.plugins.forms.business.FormResponse;
import fr.paris.lutece.test.LuteceTestCase;
import fr.paris.lutece.test.mocks.MockHttpServletRequest;

/**
 * The front office URL markers of the forms provider, used by the workflow tasks (for example the PDF task of module-workflow-formstopdf).
 */
public class GenericFormsProviderUrlMarkersTest extends LuteceTestCase
{
    private static final int ID_RESPONSE = 987654;

    /**
     * url_fo_forms_files_link leads to the files view, url_fo_forms_response_detail to the response view (FP-06)
     */
    @Test
    public void testFilesLinkIsTheFilesView( )
    {
        Form form = new Form( );
        form.setTitle( "FP06 form" );
        form.setDescription( "FP06" );
        form.setBreadcrumbName( "FP06" );
        FormHome.create( form );

        try
        {
            FormResponse formResponse = new FormResponse( );
            formResponse.setId( ID_RESPONSE );
            formResponse.setFormId( form.getId( ) );

            Map<String, Object> model = GenericFormsProvider.getValuesModel( formResponse, new MockHttpServletRequest( ), false );

            String strResponseUrl = (String) model.get( "url_fo_forms_response_detail" );
            String strFilesUrl = (String) model.get( "url_fo_forms_files_link" );

            assertTrue( strResponseUrl.contains( "view=formResponseView" ), strResponseUrl );
            assertTrue( strFilesUrl.contains( "page=formsResponse" ), strFilesUrl );
            assertTrue( strFilesUrl.contains( "view=formFileView" ), strFilesUrl );
            assertTrue( strFilesUrl.contains( "id_response=" + ID_RESPONSE ), strFilesUrl );
            assertFalse( strFilesUrl.contains( "formResponseView" ), strFilesUrl );

            // a back office with its own host: url_admin_forms_response_detail leads to the page of the response in the back office
            System.setProperty( "lutece.prod.url", "https://front.example.test/site" );
            System.setProperty( "lutece.admin.prod.url", "https://admin.example.test/site" );
            model = GenericFormsProvider.getValuesModel( formResponse, new MockHttpServletRequest( ), false );
            assertEquals( "https://admin.example.test/site/jsp/admin/plugins/forms/ManageDirectoryFormResponseDetails.jsp?view=view_form_response_details&id_form_response="
                    + ID_RESPONSE, model.get( "url_admin_forms_response_detail" ) );
            assertTrue( ( (String) model.get( "url_fo_forms_response_detail" ) ).startsWith( "https://front.example.test/site/jsp/site/" ) );
        }
        finally
        {
            System.clearProperty( "lutece.prod.url" );
            System.clearProperty( "lutece.admin.prod.url" );
            FormHome.remove( form.getId( ) );
        }
    }
}
