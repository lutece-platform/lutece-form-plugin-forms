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
package fr.paris.lutece.plugins.forms.business;

import java.util.HashSet;
import java.util.Set;

import javax.validation.constraints.NotEmpty;

import com.fasterxml.jackson.annotation.JsonIgnore;

import fr.paris.lutece.portal.service.util.AppLogService;

/**
 * This is the business class for the object Control
 */
public class Control implements Cloneable
{
    private int _nId;

    private String _strValue;

    private String _strErrorMessage;

    // @Min( value = 1, message = "#i18n{forms.validation.control.Question.notEmpty}" )
    private Set<Integer> _listIdQuestion;

    @NotEmpty( message = "#i18n{forms.validation.control.ValidatorName.notEmpty}" )
    private String _strValidatorName;

    @NotEmpty( message = "#i18n{forms.validation.control.ControlType.notEmpty}" )
    private String _strControlType;

    private int _nIdControlTarget;
    
    private int _nIdControlGroup;

    private boolean _bActive = true;

    /**
     * @return the _nId
     */
    public int getId( )
    {
        return _nId;
    }

    /**
     * @param nId
     *            the nId to set
     */
    public void setId( int nId )
    {
        this._nId = nId;
    }

    /**
     * @return the _strValue
     */
    public String getValue( )
    {
        return _strValue;
    }

    /**
     * @param strValue
     *            the strValue to set
     */
    public void setValue( String strValue )
    {
        this._strValue = strValue;
    }

    /**
     * @return the _strErrorMessage
     */
    public String getErrorMessage( )
    {
        return _strErrorMessage;
    }

    /**
     * @param strErrorMessage
     *            the strErrorMessage to set
     */
    public void setErrorMessage( String strErrorMessage )
    {
        this._strErrorMessage = strErrorMessage;
    }

    /**
     * @return the _ListIdQuestion
     */
    public Set<Integer> getListIdQuestion( )
    {
        return _listIdQuestion;
    }

    /**
     * @param listIdQuestion
     *            the listIdQuestion to set
     */
    public void setListIdQuestion( Set<Integer> listIdQuestion )
    {
        this._listIdQuestion = listIdQuestion;
    }

    /**
     * @return the _strValidatorName
     */
    public String getValidatorName( )
    {
        return _strValidatorName;
    }

    /**
     * @param strValidatorName
     *            the strValidatorName to set
     */
    public void setValidatorName( String strValidatorName )
    {
        this._strValidatorName = strValidatorName;
    }

    /**
     * @return the _strControlType
     */
    public String getControlType( )
    {
        return _strControlType;
    }

    /**
     * @param strControlType
     *            the strControlType to set
     */
    public void setControlType( String strControlType )
    {
        this._strControlType = strControlType;
    }

    /**
     * 
     * @return the _nIdTargetFormDisplay
     */
    public int getIdControlTarget( )
    {
        return _nIdControlTarget;
    }

    /**
     * 
     * @param nIdControlTarget
     *            the nIdControlTarget to set
     */
    public void setIdControlTarget( int nIdControlTarget )
    {
        this._nIdControlTarget = nIdControlTarget;
    }

    public int getIdControlGroup() {
		return _nIdControlGroup;
	}

	public void setIdControlGroup(int nIdControlGroup) {
		this._nIdControlGroup = nIdControlGroup;
	}

	/**
     * Gives the first of the questions driving this control, the one every reader that needs a single question relies on.
     * 
     * The set is empty when the questions have been removed without the control : asking its iterator for an element then throws, which is why no caller
     * should read it directly.
     * 
     * @return the identifier of the first driving question, -1 when no question drives this control any more
     */
    public int getIdFirstQuestion( )
    {
        if ( _listIdQuestion == null || _listIdQuestion.isEmpty( ) )
        {
            return -1;
        }

        return _listIdQuestion.iterator( ).next( );
    }

    /**
     * The state is inherited from the questions of the control, it is not stored : read from the database, never exported.
     * 
     * @return true if the control is active, false when one of its questions is disabled
     */
    @JsonIgnore
    public boolean isActive( )
    {
        return _bActive;
    }

    /**
     * @param bActive
     *            true if the control is active
     */
    @JsonIgnore
    public void setActive( boolean bActive )
    {
        _bActive = bActive;
    }

    /**
     * {@inheritDoc}
     * 
     * @throws CloneNotSupportedException
     */
    @Override
    public Control clone( )
    {
        Control controlNew = new Control( );

        try
        {
            controlNew = (Control) super.clone( );
        }
        catch( CloneNotSupportedException e )
        {
            AppLogService.error( e );
        }

        controlNew.setId( _nId );
        controlNew.setListIdQuestion( _listIdQuestion != null ? new HashSet<>( _listIdQuestion ) : null );
        controlNew.setControlType( _strControlType );
        controlNew.setErrorMessage( _strErrorMessage );
        controlNew.setIdControlTarget( _nIdControlTarget );
        controlNew.setValidatorName( _strValidatorName );
        controlNew.setValue( _strValue );
        controlNew.setIdControlGroup(_nIdControlGroup);

        return controlNew;
    }
}
