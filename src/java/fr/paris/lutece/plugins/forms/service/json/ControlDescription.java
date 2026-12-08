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
import java.util.List;

/**
 * A condition described with the titles and labels it had in the form it was exported from. The identifiers of a control mean nothing in another
 * form or instance: when the import has to leave the condition out, this description tells the administrator what to set again.
 */
public class ControlDescription
{
    private int _nIdControl;
    private String _strValidatorName;
    private List<String> _listQuestionTitles = new ArrayList<>( );
    private String _strValue;
    private String _strLogicalOperator;

    /**
     * @return the identifier of the control in the exported form
     */
    public int getIdControl( )
    {
        return _nIdControl;
    }

    /**
     * @param nIdControl
     *            the identifier of the control in the exported form
     */
    public void setIdControl( int nIdControl )
    {
        _nIdControl = nIdControl;
    }

    /**
     * @return the bean name of the validator
     */
    public String getValidatorName( )
    {
        return _strValidatorName;
    }

    /**
     * @param strValidatorName
     *            the bean name of the validator
     */
    public void setValidatorName( String strValidatorName )
    {
        _strValidatorName = strValidatorName;
    }

    /**
     * @return the titles of the questions the condition checks
     */
    public List<String> getQuestionTitles( )
    {
        return new ArrayList<>( _listQuestionTitles );
    }

    /**
     * @param listQuestionTitles
     *            the titles of the questions the condition checks
     */
    public void setQuestionTitles( List<String> listQuestionTitles )
    {
        _listQuestionTitles = ( listQuestionTitles == null ) ? new ArrayList<>( ) : new ArrayList<>( listQuestionTitles );
    }

    /**
     * @return the expected value, the title of the answer when the value designates one
     */
    public String getValue( )
    {
        return _strValue;
    }

    /**
     * @param strValue
     *            the expected value, the title of the answer when the value designates one
     */
    public void setValue( String strValue )
    {
        _strValue = strValue;
    }

    /**
     * @return the logical operator of the group of the condition, null when it stands alone
     */
    public String getLogicalOperator( )
    {
        return _strLogicalOperator;
    }

    /**
     * @param strLogicalOperator
     *            the logical operator of the group of the condition, null when it stands alone
     */
    public void setLogicalOperator( String strLogicalOperator )
    {
        _strLogicalOperator = strLogicalOperator;
    }
}
