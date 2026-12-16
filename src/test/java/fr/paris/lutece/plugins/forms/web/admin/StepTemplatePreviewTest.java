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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Locale;
import java.util.Map;

import org.junit.jupiter.api.Test;

import fr.paris.lutece.plugins.forms.service.FixedProviderStepService;
import fr.paris.lutece.plugins.forms.service.json.IStepTemplateProvider;
import fr.paris.lutece.plugins.forms.service.json.StepJsonData;
import fr.paris.lutece.plugins.forms.service.json.StepTemplatePreview;
import fr.paris.lutece.plugins.forms.service.json.StepTemplatePreviewField;
import fr.paris.lutece.portal.service.template.AppTemplateService;
import fr.paris.lutece.portal.web.cdi.mvc.Models;
import fr.paris.lutece.test.LuteceTestCase;
import fr.paris.lutece.util.ReferenceItem;
import fr.paris.lutece.util.ReferenceList;

/**
 * The previews of the step templates (LUT-35694): the model of the form builder and the number of questions shown in the template selector
 */
public class StepTemplatePreviewTest extends LuteceTestCase
{
    private static final String MARK_DESCRIPTIONS = "step_template_descriptions";
    private static final String MARK_PREVIEWS = "step_template_previews";
    private static final String TEMPLATE_PREVIEW = "<#include \"/admin/plugins/forms/step_template_choice.html\" />"
            + "<@stepTemplatePreviewContent item=item preview=preview />";

    /**
     * Without a step template provider, the builder gets empty maps
     */
    @Test
    public void testPutStepTemplatePreviewsWithoutProvider( ) throws Exception
    {
        Map<String, Object> model = putStepTemplatePreviews( null );

        assertEquals( Collections.emptyMap( ), model.get( MARK_DESCRIPTIONS ) );
        assertEquals( Collections.emptyMap( ), model.get( MARK_PREVIEWS ) );
    }

    /**
     * A provider that answers null maps: the builder gets empty maps, never null
     */
    @Test
    public void testPutStepTemplatePreviewsWithNullMaps( ) throws Exception
    {
        Map<String, Object> model = putStepTemplatePreviews( new TestProvider( null, null ) );

        assertEquals( Collections.emptyMap( ), model.get( MARK_DESCRIPTIONS ) );
        assertEquals( Collections.emptyMap( ), model.get( MARK_PREVIEWS ) );
    }

    /**
     * A provider with descriptions and previews: the builder gets them as they are
     */
    @Test
    public void testPutStepTemplatePreviewsWithMaps( ) throws Exception
    {
        Map<String, String> mapDescriptions = Map.of( "1", "Identity of the user" );
        Map<String, StepTemplatePreview> mapPreviews = Map.of( "1", newPreview( 2 ) );

        Map<String, Object> model = putStepTemplatePreviews( new TestProvider( mapDescriptions, mapPreviews ) );

        assertSame( mapDescriptions, model.get( MARK_DESCRIPTIONS ) );
        assertSame( mapPreviews, model.get( MARK_PREVIEWS ) );
    }

    /**
     * The default method of the provider interface gives no preview
     */
    @Test
    public void testDefaultProviderHasNoPreview( )
    {
        IStepTemplateProvider provider = new IStepTemplateProvider( )
        {
            @Override
            public ReferenceList getStepTemplateList( )
            {
                return new ReferenceList( );
            }

            @Override
            public StepJsonData getStepTemplateData( int idTemplate )
            {
                return null;
            }

            @Override
            public String getProviderBeanName( )
            {
                return "test";
            }
        };

        assertTrue( provider.getStepTemplatePreviews( ).isEmpty( ) );
    }

    /**
     * The groups are not counted as questions
     */
    @Test
    public void testQuestionCountIgnoresGroups( )
    {
        StepTemplatePreview preview = newPreview( 3 );
        StepTemplatePreviewField group = new StepTemplatePreviewField( );
        group.setTitle( "Group" );
        group.setGroup( true );
        preview.getFields( ).add( 0, group );

        assertEquals( 4, preview.getFields( ).size( ) );
        assertEquals( 3, preview.getQuestionCount( ) );
        assertEquals( 0, new StepTemplatePreview( ).getQuestionCount( ) );
    }

    /**
     * The number of questions of the selector is in the singular for one question only, in English as in French; no question is written out
     */
    @Test
    public void testQuestionCountLabel( )
    {
        assertTrue( renderPreview( 0, Locale.ENGLISH ).contains( "no questions" ) );
        assertTrue( renderPreview( 1, Locale.ENGLISH ).contains( "1 question<" ) );
        assertTrue( renderPreview( 2, Locale.ENGLISH ).contains( "2 questions<" ) );
        assertTrue( renderPreview( 0, Locale.FRENCH ).contains( "aucune question" ) );
        assertTrue( renderPreview( 1, Locale.FRENCH ).contains( "1 question<" ) );
        assertTrue( renderPreview( 2, Locale.FRENCH ).contains( "2 questions<" ) );
    }

    private static String renderPreview( int nQuestions, Locale locale )
    {
        Map<String, Object> model = new HashMap<>( );
        model.put( "item", new ReferenceItem( ) );
        ( (ReferenceItem) model.get( "item" ) ).setCode( "1" );
        ( (ReferenceItem) model.get( "item" ) ).setName( "Identity" );
        model.put( "preview", newPreview( nQuestions ) );
        return AppTemplateService.getTemplateFromStringFtl( TEMPLATE_PREVIEW, locale, model ).getHtml( );
    }

    private static StepTemplatePreview newPreview( int nQuestions )
    {
        StepTemplatePreview preview = new StepTemplatePreview( );
        for ( int i = 1; i <= nQuestions; i++ )
        {
            StepTemplatePreviewField field = new StepTemplatePreviewField( );
            field.setTitle( "Question " + i );
            preview.getFields( ).add( field );
        }
        return preview;
    }

    /**
     * Calls the private FormBuilderJspBean.putStepTemplatePreviews with a step service that answers the given provider
     */
    private static Map<String, Object> putStepTemplatePreviews( IStepTemplateProvider provider ) throws Exception
    {
        FormBuilderJspBean bean = new FormBuilderJspBean( );
        Field fieldStepService = FormBuilderJspBean.class.getDeclaredField( "_stepService" );
        fieldStepService.setAccessible( true );
        fieldStepService.set( bean, new FixedProviderStepService( provider ) );
        MapModels model = new MapModels( );
        Method method = FormBuilderJspBean.class.getDeclaredMethod( "putStepTemplatePreviews", Models.class );
        method.setAccessible( true );
        method.invoke( bean, model );
        return model.asMap( );
    }

    /**
     * A provider answering the given maps
     */
    private static final class TestProvider implements IStepTemplateProvider
    {
        private final Map<String, String> _mapDescriptions;
        private final Map<String, StepTemplatePreview> _mapPreviews;

        TestProvider( Map<String, String> mapDescriptions, Map<String, StepTemplatePreview> mapPreviews )
        {
            _mapDescriptions = mapDescriptions;
            _mapPreviews = mapPreviews;
        }

        @Override
        public ReferenceList getStepTemplateList( )
        {
            return new ReferenceList( );
        }

        @Override
        public Map<String, String> getStepTemplateDescriptions( )
        {
            return _mapDescriptions;
        }

        @Override
        public Map<String, StepTemplatePreview> getStepTemplatePreviews( )
        {
            return _mapPreviews;
        }

        @Override
        public StepJsonData getStepTemplateData( int idTemplate )
        {
            return null;
        }

        @Override
        public String getProviderBeanName( )
        {
            return "testStepTemplateProvider";
        }
    }

    /**
     * A model backed by a map
     */
    private static final class MapModels implements Models
    {
        private final Map<String, Object> _map = new HashMap<>( );

        @Override
        public Models put( String strKey, Object value )
        {
            _map.put( strKey, value );
            return this;
        }

        @Override
        public Object get( String strKey )
        {
            return _map.get( strKey );
        }

        @Override
        public <T> T get( String strKey, Class<T> clazz )
        {
            return clazz.cast( _map.get( strKey ) );
        }

        @Override
        public Map<String, Object> asMap( )
        {
            return _map;
        }

        @Override
        public Iterator<String> iterator( )
        {
            return _map.keySet( ).iterator( );
        }
    }
}
