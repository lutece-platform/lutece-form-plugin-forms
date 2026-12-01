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

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import jakarta.inject.Inject;
import jakarta.servlet.http.HttpServletRequest;

import org.apache.commons.lang3.math.NumberUtils;

import fr.paris.lutece.api.user.User;
import fr.paris.lutece.plugins.forms.business.Form;
import fr.paris.lutece.plugins.forms.business.FormHome;
import fr.paris.lutece.plugins.forms.business.form.FormItemSortConfig;
import fr.paris.lutece.plugins.forms.service.FormsResourceIdService;
import fr.paris.lutece.plugins.forms.util.FormsConstants;
import fr.paris.lutece.portal.service.admin.AccessDeniedException;
import fr.paris.lutece.portal.service.admin.AdminUserService;
import fr.paris.lutece.portal.service.rbac.RBACService;
import fr.paris.lutece.portal.service.security.SecurityTokenHandler;
import fr.paris.lutece.portal.service.security.SecurityTokenService;
import fr.paris.lutece.portal.service.template.AppTemplateService;
import fr.paris.lutece.portal.service.util.AppPathService;
import fr.paris.lutece.portal.service.util.AppPropertiesService;
import fr.paris.lutece.portal.service.workgroup.AdminWorkgroupService;
import fr.paris.lutece.portal.util.mvc.admin.MVCAdminJspBean;
import fr.paris.lutece.portal.web.cdi.mvc.Models;
import fr.paris.lutece.portal.web.util.LocalizedDelegatePaginator;
import fr.paris.lutece.util.html.AbstractPaginator;
import fr.paris.lutece.util.html.HtmlTemplate;
import fr.paris.lutece.util.url.UrlItem;

/**
 * Abstract Jsp Bean for plugin-forms
 */
public abstract class AbstractJspBean extends MVCAdminJspBean
{
    /**
     * Generated serial UID
     */
    private static final long serialVersionUID = 3421909824044642013L;

    protected static final String UNAUTHORIZED = "Unauthorized";
    protected static final String MESSAGE_ERROR_TOKEN = "Invalid security token";

    // Properties
    protected static final String PROPERTY_DEFAULT_LIST_ITEM_PER_PAGE = "forms.itemsPerPage";

    // Parameters
    private static final String PARAMETER_PAGE_INDEX = "page_index";

    // Markers
    private static final String MARK_PAGINATOR = "paginator";
    private static final String MARK_NB_ITEMS_PER_PAGE = "nb_items_per_page";

    /**
     * Mark of the security tokens of the actions called by a link (GET), by action: the core checks them as the parameter _csrftoken
     */
    protected static final String MARK_LINK_TOKENS = "link_tokens";

    // Variables
    protected String _strCurrentPageIndex;
    protected int _nItemsPerPage;
    protected LocalizedDelegatePaginator<Integer> _paginator;
    protected transient FormItemSortConfig _formItemSortConfig;

    @Inject
    private SecurityTokenService _securityTokenService;
    @Inject
    private SecurityTokenHandler _securityTokenHandler;
    @Inject
    private Models _models;

    /**
     * The model of the current request, shared with the views of the controller: getPage( strTitle, strTemplate ) renders it
     * 
     * @return the model of the request
     */
    protected Models getRequestModel( )
    {
        return _models;
    }

    /**
     * Render a template with the model of the request, for a page that wraps its content itself (getAdminPage). The token of the view is put in
     * the model at render time, as getPage does: SecurityTokenService.getToken writes the token of each action it creates into the model, the
     * forms of the page must carry the token of the view.
     * 
     * @param strTemplate
     *            the template
     * @param locale
     *            the locale
     * @param request
     *            the request
     * @return the rendered template
     */
    protected HtmlTemplate getTemplateWithPageToken( String strTemplate, Locale locale, HttpServletRequest request )
    {
        String strToken = _securityTokenHandler.resolveTokenValue( request );
        if ( strToken != null )
        {
            _models.put( SecurityTokenHandler.MARK_CSRF_TOKEN, strToken );
        }
        return AppTemplateService.getTemplate( strTemplate, locale, _models );
    }

    protected void initiatePaginatorProperties( HttpServletRequest request )
    {
        _strCurrentPageIndex = AbstractPaginator.getPageIndex( request, AbstractPaginator.PARAMETER_PAGE_INDEX, _strCurrentPageIndex );
        // A page index that is not a positive number (page_index=0, typed or bookmarked) is the first page: it must not stay in the session
        _strCurrentPageIndex = String.valueOf( getCurrentPageIndex( ) );
        int nDefaultItemsPerPage = AppPropertiesService.getPropertyInt( PROPERTY_DEFAULT_LIST_ITEM_PER_PAGE, 50 );
        _nItemsPerPage = AbstractPaginator.getItemsPerPage( request, AbstractPaginator.PARAMETER_ITEMS_PER_PAGE, _nItemsPerPage, nDefaultItemsPerPage );

    }

    /**
     * Return a model that contains the list and paginator information
     * 
     * @param request
     *            The HTTP request
     * @param strBookmark
     *            The bookmark with the items of the current pagination
     * @param list
     *            The list of item to paginate
     * @param strUrl
     *            The url to used for the pagination
     * @return the model populated with informations of the paginator
     */
    protected Models getPaginatedListModel( HttpServletRequest request, String strBookmark, List<Integer> list, String strUrl, int nbTotalItems )
    {
        _strCurrentPageIndex = AbstractPaginator.getPageIndex( request, AbstractPaginator.PARAMETER_PAGE_INDEX, _strCurrentPageIndex );
        // A page index that is not a positive number (page_index=0, typed or bookmarked) is the first page: it must not stay in the session
        _strCurrentPageIndex = String.valueOf( getCurrentPageIndex( ) );

        // Paginator
        _paginator = new LocalizedDelegatePaginator<>( list, _nItemsPerPage, strUrl, PARAMETER_PAGE_INDEX, _strCurrentPageIndex, nbTotalItems, getLocale( ) );

        Models model = getRequestModel( );
        model.put( MARK_NB_ITEMS_PER_PAGE, String.valueOf( _nItemsPerPage ) );
        model.put( MARK_PAGINATOR, _paginator );
        model.put( strBookmark, _paginator.getPageItems( ) );

        return model;
    }
    
    /**
     * Build the configuration to use for sort the FormResponseItem with the information from the request
     * 
     * @param request
     *            The request to retrieve the values for the sort from
     */
    protected void buildFormItemSortConfiguration( HttpServletRequest request )
    {
        String strColumnToSortPosition = request.getParameter( FormsConstants.PARAMETER_SORT_COLUMN_POSITION );
        int nColumnToSortPosition = -1;
        if ( strColumnToSortPosition != null )
        {
            nColumnToSortPosition = NumberUtils.toInt( strColumnToSortPosition, NumberUtils.INTEGER_MINUS_ONE );
        }
        String strParamSortKey = request.getParameter( FormsConstants.PARAMETER_SORT_ATTRIBUTE_NAME );
        if ( strParamSortKey != null ) {
        	String strAscSort = request.getParameter( FormsConstants.PARAMETER_SORT_ASC_VALUE );
            boolean bAscSort = Boolean.parseBoolean( strAscSort );

            _formItemSortConfig = new FormItemSortConfig( nColumnToSortPosition, strParamSortKey, bAscSort );
        }
    }

    /**
     * Reset current paginator page index to 1
     */
    protected void resetCurrentPaginatorPageIndex( )
    {
        _strCurrentPageIndex = "1";
    }

    /**
     * Return the paginator
     * 
     * @return the paginator
     */
    protected LocalizedDelegatePaginator<Integer> getPaginator( )
    {
        return _paginator;
    }

    /**
     * Return the URL of the JSP manage step
     * 
     * @param request
     *            The HTTP request
     * @return The URL of the JSP manage step
     */
    protected String getJspManageSteps( HttpServletRequest request )
    {
        return AppPathService.getBaseUrl( request ) + FormsConstants.JSP_MANAGE_STEPS;
    }

    /**
     * Redirect to the URL of View manage step for the given
     * 
     * @param request
     *            The HTTP request
     * @param nIdForm
     *            The Form identifier
     * @return The URL of the JSP manage step
     */
    protected String redirectToViewManageSteps( HttpServletRequest request, int nIdForm )
    {
        UrlItem url = new UrlItem( getJspManageSteps( request ) );

        url.addParameter( FormsConstants.PARAMETER_ID_FORM, nIdForm );
        return redirect( request, url.getUrl( ) );
    }

    /**
     * Return the URL of the JSP manage form
     * 
     * @param request
     *            The HTTP request
     * @return The URL of the JSP manage form
     */
    protected String getJspManageForm( HttpServletRequest request )
    {
        return AppPathService.getBaseUrl( request ) + FormsConstants.JSP_MANAGE_FORMS;
    }

    /**
     * Redirect to the URL of view manage form
     * 
     * @param request
     *            The HTTP request
     * @return The URL of the JSP manage form
     */
    protected String redirectToViewManageForm( HttpServletRequest request )
    {
        return redirect( request, getJspManageForm( request ) );
    }

    /**
     * Check is user is authorized to access to given permission, on given resource and ressource Type. Throws AccessDeniedException if he isnt
     * 
     * @param strRessourceType
     *            The resource type code
     * @param strResource
     *            The resource
     * @param strPermissionName
     *            The permission name
     * @param request
     *            The HttpServletRequest
     * @throws AccessDeniedException
     *             An access denied exception
     */
    protected void checkUserPermission( String strRessourceType, String strResource, String strPermissionName, HttpServletRequest request, String actionCsrf )
            throws AccessDeniedException
    {
    	// CSRF Token control
        if ( actionCsrf != null && !_securityTokenService.validate( request, actionCsrf ) )
        {
            throw new AccessDeniedException( MESSAGE_ERROR_TOKEN );
        }
        if ( !RBACService.isAuthorized( strRessourceType, strResource, strPermissionName, (User) AdminUserService.getAdminUser( request ) ) )
        {
            throw new AccessDeniedException( UNAUTHORIZED );
        }
    }
    
    /**
     * Checks that the user has a permission on a form and belongs to its workgroup (a form of another workgroup is hidden from the list of the forms,
     * and its identifier typed in a URL must not open it)
     *
     * @param nIdForm
     *            the id of the form
     * @param strPermissionName
     *            the RBAC permission
     * @param request
     *            the request
     * @param actionCsrf
     *            the action whose security token is checked, or null
     * @throws AccessDeniedException
     *             if the token is invalid, the user lacks the permission, or the form is missing or out of his workgroups
     */
    protected void checkFormPermission( int nIdForm, String strPermissionName, HttpServletRequest request, String actionCsrf ) throws AccessDeniedException
    {
        checkUserPermission( Form.RESOURCE_TYPE, String.valueOf( nIdForm ), strPermissionName, request, actionCsrf );
        checkWorkgroupPermission( nIdForm, request );
    }

    /**
     * Populates a bean with the editable fields of the request only. A bean loaded from the database must be populated this way: its identifier,
     * the identifier of its parent and its nested objects are never in the list, so a parameter can not make the update write on another row or
     * act on another object than the one whose rights were checked.
     *
     * @param bean
     *            the bean to populate
     * @param request
     *            the request
     * @param setEditable
     *            the names of the editable properties of the bean (as the bean names them, e.g. idWorkflow)
     */
    protected void populateEditable( Object bean, HttpServletRequest request, Set<String> setEditable )
    {
        populate( bean, new EditableFieldsRequest( request, setEditable ), request.getLocale( ) );
    }

    /**
     * Check that the user can modify every form referenced by the parameters of the request (form, step, question, group, display, entry, transition,
     * control), whatever the parameter the controller reads
     * 
     * @param request
     *            the request
     * @throws AccessDeniedException
     *             if the user is not authorized on one of the forms
     */
    protected void checkUserPermissionOnReferencedForms( HttpServletRequest request ) throws AccessDeniedException
    {
        for ( int nIdForm : ReferencedFormsResolver.getReferencedFormIds( request ) )
        {
            checkUserPermission( Form.RESOURCE_TYPE, String.valueOf( nIdForm ), FormsResourceIdService.PERMISSION_MODIFY, request, null );
            checkWorkgroupPermission( nIdForm, request );
        }
    }

    /**
     * Put in the model a security token for each action called by a link of the page (GET). The core checks the token of an action whatever the HTTP
     * method: the link carries it as the parameter _csrftoken. The page puts its own token back at render time (getPage, getTemplateWithPageToken).
     * 
     * @param request
     *            the request
     * @param model
     *            the model of the page
     * @param actions
     *            the actions called by a link of the page (the securityTokenAction of the action when it declares one)
     */
    protected void putLinkTokens( HttpServletRequest request, Models model, String... actions )
    {
        Map<String, String> mapLinkTokens = new HashMap<>( );
        for ( String strAction : actions )
        {
            mapLinkTokens.put( strAction, _securityTokenService.getToken( request, strAction ) );
        }
        model.put( MARK_LINK_TOKENS, mapLinkTokens );
    }

    /**
     * Get a security token for the given action
     * 
     * @param request
     *            the request
     * @param strAction
     *            the action
     * @return the token
     */
    protected String getSecurityToken( HttpServletRequest request, String strAction )
    {
        return _securityTokenService.getToken( request, strAction );
    }

    protected void checkWorkgroupPermission(int nIdForm, HttpServletRequest request) throws AccessDeniedException
    {
    	Form form = FormHome.findByPrimaryKey(nIdForm);
    	if (form == null)
    	{
    		throw new AccessDeniedException( UNAUTHORIZED );
    	}
    	checkWorkgroupPermission(form, request);
    }
    
    protected void checkWorkgroupPermission(Form form, HttpServletRequest request) throws AccessDeniedException
    {
    	if (!AdminWorkgroupService.isAuthorized(form, (User) AdminUserService.getAdminUser( request )))
    	{
    		throw new AccessDeniedException( UNAUTHORIZED );
    	}
    }

    /**
     * Return the current page index as int
     * 
     * @return the current page index
     */
    private int getCurrentPageIndex( )
    {
        return Math.max( 1, NumberUtils.toInt( _strCurrentPageIndex, 1 ) );
    }

    /**
     * Get the index start
     * 
     * @return the started index
     */
    protected int getIndexStart( )
    {
        return ( getCurrentPageIndex( ) - 1 ) * _nItemsPerPage;
    }
}
