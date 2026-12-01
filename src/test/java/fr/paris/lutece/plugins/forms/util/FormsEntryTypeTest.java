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
package fr.paris.lutece.plugins.forms.util;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import fr.paris.lutece.plugins.genericattributes.business.EntryType;
import fr.paris.lutece.plugins.genericattributes.business.EntryTypeHome;
import fr.paris.lutece.test.LuteceTestCase;

/**
 * Only an entry type of the forms is usable in a form, by the screen or by a JSON import (G03-2)
 */
public class FormsEntryTypeTest extends LuteceTestCase
{
    private EntryType _otherPluginType;

    @BeforeEach
    protected void createType( )
    {
        _otherPluginType = new EntryType( );
        _otherPluginType.setTitle( "SQL list of another plugin" );
        _otherPluginType.setBeanName( "otherplugin.entryTypeSelectSQL" );
        _otherPluginType.setPlugin( "otherplugin" );
        _otherPluginType.setGroup( false );
        _otherPluginType.setComment( false );
        _otherPluginType.setMyLuteceUser( false );
        _otherPluginType = EntryTypeHome.create( _otherPluginType );
    }

    @AfterEach
    protected void removeType( )
    {
        EntryTypeHome.remove( _otherPluginType.getIdType( ) );
    }

    @Test
    public void testTypeOfAnotherPluginRefused( )
    {
        assertFalse( FormsEntryUtils.isFormsEntryType( _otherPluginType ) );
        assertNull( FormsEntryUtils.createEntryByType( _otherPluginType.getIdType( ) ) );
    }

    @Test
    public void testTypeOfTheFormsAccepted( )
    {
        EntryType formsType = EntryTypeHome.getList( "forms" ).stream( ).filter( type -> !type.isInactive( ) ).findFirst( ).orElseThrow( );
        assertTrue( FormsEntryUtils.isFormsEntryType( formsType ) );
    }
}
