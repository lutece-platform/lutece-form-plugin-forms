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

import java.io.Serial;
import java.io.Serializable;
import java.security.GeneralSecurityException;
import java.sql.Timestamp;
import java.util.List;

import org.apache.commons.lang3.StringUtils;

import fr.paris.lutece.portal.service.resource.IExtendableResource;
import fr.paris.lutece.portal.service.security.RsaService;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * This is the business class for the object FormResponse
 */
public class FormResponse implements IExtendableResource, Serializable
{
    private static final Logger LOGGER = LogManager.getLogger( );
    /**
     * Form response resource type
     */
    public static final String RESOURCE_TYPE = "FORMS_FORM_RESPONSE";
    public static final int STATUS_PUBLISHED = 1;
    public static final int STATUS_DELETING = 2;
    @Serial
    private static final long serialVersionUID = -7653906658667747872L;

    private int _nId;

    private int _nFormId;

    private String _strGuid;

    private Timestamp _dateCreation;

    private Timestamp _dateUpdate;

    /**
     * If response is an backup response
     */
    private boolean _bFromSave;

    private int _nStatus;

    private Timestamp _dateUpdateStatus;

    private List<FormResponseStep> _listFormResponseStep;
    
    private String _strRole;
    
    private String _strAdmin;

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
     * @return the _nFormId
     */
    public int getFormId( )
    {
        return _nFormId;
    }

    /**
     * @param nFormId
     *            the nFormId to set
     */
    public void setFormId( int nFormId )
    {
        this._nFormId = nFormId;
    }

    /**
     * @return the _strGuid
     */
    public String getGuid( )
    {
        return _strGuid;
    }

    /**
     * @param strGuid
     *            the strGuid to set
     */
    public void setGuid( String strGuid )
    {
        this._strGuid = strGuid;
    }

    /**
     * @return the RSA-encrypted guid 
     */
    public String getEncryptedGuid( )
    {
        if ( StringUtils.isNotEmpty( _strGuid ) )
        {
            try
            {
                return RsaService.encryptRsa( _strGuid );
            }
            catch( GeneralSecurityException e )
            {
                LOGGER.error( "Error Encrypting guid", e );
            }
        }
        return StringUtils.EMPTY;
    }
    
    /**
     * @return the _dateCreation
     */
    public Timestamp getCreation( )
    {
        return _dateCreation;
    }

    /**
     * @param dateCreation
     *            the dateCreation to set
     */
    public void setDateCreation( Timestamp dateCreation )
    {
        this._dateCreation = dateCreation;
    }

    /**
     * @return the _dateUpdate
     */
    public Timestamp getUpdate( )
    {
        return _dateUpdate;
    }

    /**
     * @param dateUpdate
     *            the dateUpdate to set
     */
    public void setUpdate( Timestamp dateUpdate )
    {
        this._dateUpdate = dateUpdate;
    }

    /**
     * is an backup response
     *
     * @return the _bFromSave
     */
    public boolean isFromSave( )
    {
        return _bFromSave;
    }

    /**
     * set if the response is an backup response
     *
     * @param bFromSave
     *            the bFromSave to set
     */
    public void setFromSave( boolean bFromSave )
    {
        this._bFromSave = bFromSave;
    }

    /**
     * check whether the formResponse is published
     * 
     * @return true if formResponse is published, false otherwise
     */
    public boolean isPublished( )
    {
        return STATUS_PUBLISHED == _nStatus;
    }

    /**
     * @param bPublished
     *            the bPublished to set
     * @deprecated use setStatus() instead
     */
    @Deprecated
    public void setPublished( boolean bPublished )
    {
        this._nStatus = bPublished ? STATUS_PUBLISHED : 0;
    }

    /**
     * @return the _dateUpdate
     */
    public Timestamp getUpdateStatus( )
    {
        return _dateUpdateStatus;
    }

    /**
     * @param dateUpdate
     *            the dateUpdate to set
     */
    public void setUpdateStatus( Timestamp dateUpdateStatus )
    {
        this._dateUpdateStatus = dateUpdateStatus;
    }

    /**
     * Gives the steps containing responses
     * 
     * @return the steps
     */
    public List<FormResponseStep> getSteps( )
    {
        return _listFormResponseStep;
    }

    /**
     * Sets the steps containing responses
     * 
     * @param listFormResponseStep
     *            the list of steps
     */
    public void setSteps( List<FormResponseStep> listFormResponseStep )
    {
        _listFormResponseStep = listFormResponseStep;
    }
    
    /**
     * Gets the  formResponse role
     * 
     * @return formResponse role as a String
     */
    public String getRole( )
    {
        return _strRole;
    }

    /**
     *  Sets the formResponse role
     * 
     * @param strRole
     *            The role 
     */
    public void setRole( String strRole )
    {
        _strRole =  strRole;
    }

    /**
     * Gets the formResponse admin depositary
     * 
     * @return formResponse admin as a String
     */
    public String getAdmin( )
    {
        return _strAdmin;
    }

    /**
     *  Sets the formResponse admin depositary
     * 
     * @param strRole
     *            The admin depositary
     */
    public void setAdmin( String strAdmin )
    {
        _strAdmin = strAdmin;
    }

    @Override
    public String getExtendableResourceDescription( )
    {
        return RESOURCE_TYPE + "_" + _nFormId;
    }

    @Override
    public String getExtendableResourceImageUrl( )
    {
        return null;
    }

    @Override
    public String getExtendableResourceName( )
    {
        return RESOURCE_TYPE + "_" + _nId;
    }

    @Override
    public String getExtendableResourceType( )
    {
        return RESOURCE_TYPE + "_" + _nFormId;
    }

    @Override
    public String getIdExtendableResource( )
    {
        return Integer.toString( _nId );
    }

    /**
     * Gets the formResponse status
     * 
     * @return formResponse status
     */
    public int getStatus( )
    {
        return _nStatus;
    }

    /**
     *  Sets the formResponse status
     * 
     * @param nStatus
     *            The formResponse status
     */
    public void setStatus( int nStatus )
    {
        this._nStatus = nStatus;
    }
}
