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
package fr.paris.lutece.plugins.forms.service.listener;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import fr.paris.lutece.plugins.forms.business.FormResponse;
import fr.paris.lutece.plugins.forms.service.search.IFormSearchIndexer;
import fr.paris.lutece.portal.business.event.ResourceEvent;
import fr.paris.lutece.test.LuteceTestCase;

/**
 * A resource event whose id is not the one of a form response (wildcard * of a plugin acting on all the responses) is ignored instead of
 * breaking the request that fired it
 */
public class FormResponseEventListenerTest extends LuteceTestCase
{
    private static ResourceEvent event( String strType, String strId )
    {
        ResourceEvent event = new ResourceEvent( );
        event.setTypeResource( strType );
        event.setIdResource( strId );
        return event;
    }

    @Test
    public void testFormResponseId( )
    {
        assertEquals( Integer.valueOf( 42 ), FormResponseEventListener.getFormResponseId( event( FormResponse.RESOURCE_TYPE, "42" ) ) );
        assertNull( FormResponseEventListener.getFormResponseId( event( FormResponse.RESOURCE_TYPE, "*" ) ), "wildcard" );
        assertNull( FormResponseEventListener.getFormResponseId( event( FormResponse.RESOURCE_TYPE, null ) ), "no id" );
        assertNull( FormResponseEventListener.getFormResponseId( event( "OTHER_TYPE", "42" ) ), "other resource type" );
    }

    @Test
    public void testUpdateOfARemovedFormResponse( )
    {
        List<Integer> listIndexed = new ArrayList<>( );
        FormResponseEventListener listener = new FormResponseEventListener( );
        listener._formSearchIndexer = (IFormSearchIndexer) Proxy.newProxyInstance( getClass( ).getClassLoader( ), new Class<?> [ ] {
                IFormSearchIndexer.class
        }, ( proxy, method, args ) -> {
            listIndexed.add( (Integer) args [0] );
            return null;
        } );

        listener.updatedResource( event( FormResponse.RESOURCE_TYPE, String.valueOf( Integer.MAX_VALUE ) ) );
        assertTrue( listIndexed.isEmpty( ), "a removed form response is not queued: " + listIndexed );

        listener.deletedResource( event( FormResponse.RESOURCE_TYPE, String.valueOf( Integer.MAX_VALUE ) ) );
        assertEquals( List.of( Integer.MAX_VALUE ), listIndexed, "its deletion is queued" );
    }
}
