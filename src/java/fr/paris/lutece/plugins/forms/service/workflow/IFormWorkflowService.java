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
package fr.paris.lutece.plugins.forms.service.workflow;

import java.util.List;

import fr.paris.lutece.plugins.forms.business.Form;
import fr.paris.lutece.plugins.forms.business.FormResponse;
import fr.paris.lutece.api.user.User;
import fr.paris.lutece.portal.business.user.AdminUser;

/**
 * This interface represents a workflow service for the forms
 *
 */
public interface IFormWorkflowService
{
    /**
     * Processes the workflow action when a form is created
     * 
     * @param form
     *            the form linked to the workflow
     * @param formResponse
     *            the form response to inject in the workflow
     */
    void doProcessActionOnFormCreation( Form form, FormResponse formResponse );

    /**
     * Removes the resources linked to the specified workflow and form
     * 
     * @param nIdWorkflow
     *            The workflow id
     * 
     * @param nIdForm
     *            The form id
     * 
     * @param adminUser
     *            the user performing the remove action
     */
    void removeResources( int nIdWorkflow, int nIdForm, AdminUser adminUser );

    /**
     * Removes the workflow resources of form responses in every workflow, enabled or not : a form whose workflow was changed keeps the resources of its
     * responses in the former one, and the resources are removed whatever the states the administrator is allowed to see
     *
     * @param nIdForm
     *            the identifier of the form the responses belong to
     * @param listIdFormResponse
     *            the identifiers of the form responses
     */
    void removeResourcesOfResponses( int nIdForm, List<Integer> listIdFormResponse );

    /**
     * Tells whether an action is one of the actions the current workflow of the form of a response offers on it to a user. A response keeps its
     * states in the former workflows of its form: an action of a former workflow is not one of them.
     *
     * @param formResponse
     *            the form response
     * @param nIdAction
     *            the action
     * @param user
     *            the user (an agent or a user of the site)
     * @return true if the current workflow of the form offers the action on the response
     */
    boolean isActionOfFormWorkflow( FormResponse formResponse, int nIdAction, User user );
}
