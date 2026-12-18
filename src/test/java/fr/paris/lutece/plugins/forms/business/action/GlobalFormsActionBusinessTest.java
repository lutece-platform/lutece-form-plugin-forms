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
package fr.paris.lutece.plugins.forms.business.action;

import java.util.List;
import java.util.Locale;

import org.apache.commons.collections.CollectionUtils;
import org.junit.jupiter.api.Test;

import fr.paris.lutece.plugins.forms.service.FormsPlugin;
import fr.paris.lutece.plugins.forms.util.FormsConstants;
import fr.paris.lutece.test.LuteceTestCase;

public class GlobalFormsActionBusinessTest extends LuteceTestCase
{
    @Test
    public void testSelect( )
    {
        List<GlobalFormsAction> allActions = GlobalFormsActionHome.selectAllFormActions( FormsPlugin.getPlugin( ), Locale.getDefault( ) );
        assertNotNull( allActions );
        assertTrue( CollectionUtils.isNotEmpty( allActions ) );

        GlobalFormsAction action = allActions.get( 0 );

        GlobalFormsAction loaded = GlobalFormsActionHome.selectGlobalFormActionByCode( action.getCode( ), FormsPlugin.getPlugin( ), Locale.getDefault( ) );
        assertNotNull( loaded );
        assertEquals( action.getCode( ), loaded.getCode( ) );
        assertEquals( action.getDescription( ), loaded.getDescription( ) );
        assertEquals( action.getDescriptionKey( ), loaded.getDescriptionKey( ) );
        assertEquals( action.getName( ), loaded.getName( ) );
        assertEquals( action.getNameKey( ), loaded.getNameKey( ) );
        assertEquals( action.getIconUrl( ), loaded.getIconUrl( ) );
        assertEquals( action.getResourceId( ), loaded.getResourceId( ) );
        assertEquals( action.getResourceTypeCode( ), loaded.getResourceTypeCode( ) );
        assertEquals( action.getUrl( ), loaded.getUrl( ) );
    }

    /**
     * LUT-36264 : the codes of the constants are the codes stored by the scripts, case included. HSQLDB, like PostgreSQL, compares
     * them case-sensitively (MariaDB does not).
     */
    @Test
    public void testConstantsFindTheStoredActions( )
    {
        for ( String strCode : new String [ ] { FormsConstants.ACTION_FORMS_MANAGE_MULTIVIEW_CONFIG, FormsConstants.ACTION_FORMS_EXPORT_RESPONSES } )
        {
            GlobalFormsAction action = GlobalFormsActionHome.selectGlobalFormActionByCode( strCode, FormsPlugin.getPlugin( ), Locale.getDefault( ) );
            assertNotNull( action, strCode );
            assertEquals( strCode, action.getResourceId( ) );
        }
    }
}
