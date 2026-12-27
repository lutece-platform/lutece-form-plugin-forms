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
package fr.paris.lutece.plugins.forms.service.json;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

import fr.paris.lutece.portal.service.i18n.I18nService;

/**
 * What an import or a copy could not carry, written in the language of the administrator who asked for it. An import always goes through: what
 * would point at an object of another form or instance is left out, and listed here with what has to be set again.
 */
public class ImportReport
{
    private final Locale _locale;
    private final List<String> _listMessages = new ArrayList<>( );
    private int _nIdForm;

    /**
     * Constructor
     *
     * @param locale
     *            the locale of the administrator
     */
    public ImportReport( Locale locale )
    {
        _locale = locale;
    }

    /**
     * Adds a message
     *
     * @param strKey
     *            the i18n key of the message
     * @param args
     *            its arguments, plain text: the screens escape what they display
     */
    public void add( String strKey, Object... args )
    {
        _listMessages.add( I18nService.getLocalizedString( strKey, args, _locale ) );
    }

    /**
     * @param nIdForm
     *            the id of the form created by the import
     */
    public void setIdForm( int nIdForm )
    {
        _nIdForm = nIdForm;
    }

    /**
     * @return the id of the form created by the import, 0 if there is none
     */
    public int getIdForm( )
    {
        return _nIdForm;
    }

    /**
     * @return the locale of the administrator
     */
    public Locale getLocale( )
    {
        return _locale;
    }

    /**
     * @return the messages, in the order they were added
     */
    public List<String> getMessages( )
    {
        return Collections.unmodifiableList( _listMessages );
    }
}
