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

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import fr.paris.lutece.plugins.forms.business.Control;
import fr.paris.lutece.plugins.forms.business.ControlGroup;
import fr.paris.lutece.plugins.forms.business.ControlGroupHome;
import fr.paris.lutece.plugins.forms.business.ControlHome;
import fr.paris.lutece.plugins.forms.business.ControlType;
import fr.paris.lutece.plugins.forms.business.LogicalOperator;
import fr.paris.lutece.test.LuteceTestCase;

/**
 * The group (AND / OR) of a new condition of a display is the one of the existing conditions of that display, never a group
 * named by the request, which could be the group of the conditions of another form
 */
public class FormControlGroupOfTargetTest extends LuteceTestCase
{
    private static final int ID_TARGET = 876541;
    private static final int ID_OTHER_TARGET = 876542;

    private final List<Control> _listControl = new ArrayList<>( );
    private final List<ControlGroup> _listGroup = new ArrayList<>( );

    @AfterEach
    protected void removeData( )
    {
        _listControl.forEach( control -> ControlHome.remove( control.getId( ) ) );
        _listGroup.forEach( group -> ControlGroupHome.remove( group.getId( ) ) );
    }

    private ControlGroup createGroup( )
    {
        ControlGroup group = new ControlGroup( );
        group.setLogicalOperator( LogicalOperator.OR );
        group = ControlGroupHome.create( group );
        _listGroup.add( group );
        return group;
    }

    private void createCondition( int nIdTarget, int nIdGroup )
    {
        Control control = new Control( );
        control.setControlType( ControlType.CONDITIONAL.getLabel( ) );
        control.setIdControlTarget( nIdTarget );
        control.setIdControlGroup( nIdGroup );
        control.setValidatorName( "forms.equalsSelectedValueValidator" );
        control.setValue( "1" );
        control.setErrorMessage( "" );
        Set<Integer> setIdQuestion = new HashSet<>( );
        setIdQuestion.add( 1 );
        control.setListIdQuestion( setIdQuestion );
        ControlHome.create( control );
        _listControl.add( control );
    }

    /**
     * The group of a display is the one of its conditions; a display without condition has none (0, created when the operator is chosen)
     */
    @Test
    public void testGroupComesFromTheConditionsOfTheTarget( )
    {
        ControlGroup groupOfTarget = createGroup( );
        ControlGroup groupOfOtherForm = createGroup( );
        createCondition( ID_TARGET, groupOfTarget.getId( ) );
        createCondition( ID_OTHER_TARGET, groupOfOtherForm.getId( ) );

        assertEquals( groupOfTarget.getId( ), FormControlJspBean.findControlGroupOfTarget( ID_TARGET ) );
        assertEquals( 0, FormControlJspBean.findControlGroupOfTarget( 876543 ) );
    }
}
