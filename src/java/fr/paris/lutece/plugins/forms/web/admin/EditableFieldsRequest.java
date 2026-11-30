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

import java.util.Collections;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

import fr.paris.lutece.util.bean.BeanUtil;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;

/**
 * A request that only shows the parameters of the editable fields of a bean, so that populating a bean loaded from the database can not change
 * its identifier, the identifier of its parent or a nested object (for example logo.idFile). The name of a parameter is compared once converted
 * the way the bean population converts it (id_form, idForm, id__form all give idForm), so no alias of a property outside the list goes through.
 */
final class EditableFieldsRequest extends HttpServletRequestWrapper
{
    private final Map<String, String [ ]> _mapParameters;

    /**
     * @param request
     *            the request
     * @param setEditable
     *            the names of the editable properties of the bean
     */
    EditableFieldsRequest( HttpServletRequest request, Set<String> setEditable )
    {
        super( request );

        Map<String, String [ ]> mapParameters = new HashMap<>( );

        for ( Map.Entry<String, String [ ]> entry : request.getParameterMap( ).entrySet( ) )
        {
            if ( setEditable.contains( BeanUtil.convertUnderscores( entry.getKey( ) ) ) )
            {
                mapParameters.put( entry.getKey( ), entry.getValue( ) );
            }
        }

        _mapParameters = Collections.unmodifiableMap( mapParameters );
    }

    @Override
    public Map<String, String [ ]> getParameterMap( )
    {
        return _mapParameters;
    }

    @Override
    public String getParameter( String strName )
    {
        String [ ] values = _mapParameters.get( strName );

        return ( values == null || values.length == 0 ) ? null : values [0];
    }

    @Override
    public String [ ] getParameterValues( String strName )
    {
        return _mapParameters.get( strName );
    }

    @Override
    public Enumeration<String> getParameterNames( )
    {
        return Collections.enumeration( _mapParameters.keySet( ) );
    }
}
