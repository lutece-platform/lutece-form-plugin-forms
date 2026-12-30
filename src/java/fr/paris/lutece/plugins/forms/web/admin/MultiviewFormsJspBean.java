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

import static fr.paris.lutece.plugins.forms.util.FormsConstants.MARK_ID_FORM;
import static fr.paris.lutece.plugins.forms.util.FormsConstants.PARAMETER_ID_FORM;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

import fr.paris.lutece.portal.util.mvc.utils.MVCUtils;
import jakarta.enterprise.context.SessionScoped;
import jakarta.inject.Inject;
import jakarta.inject.Named;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import fr.paris.lutece.plugins.forms.business.form.search.FormResponseSearchItem;
import org.apache.commons.collections.CollectionUtils;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.math.NumberUtils;

import fr.paris.lutece.api.user.User;
import fr.paris.lutece.plugins.asynchronousupload.service.IAsyncUploadHandler;
import fr.paris.lutece.plugins.filegenerator.service.TemporaryFileGeneratorService;
import fr.paris.lutece.plugins.forms.business.Form;
import fr.paris.lutece.plugins.forms.business.FormHome;
import fr.paris.lutece.plugins.forms.business.MultiviewConfig;
import fr.paris.lutece.plugins.forms.business.Question;
import fr.paris.lutece.plugins.forms.business.QuestionHome;
import fr.paris.lutece.plugins.forms.business.Step;
import fr.paris.lutece.plugins.forms.business.StepHome;
import fr.paris.lutece.plugins.forms.business.action.GlobalFormsAction;
import fr.paris.lutece.plugins.forms.business.action.GlobalFormsActionHome;
import fr.paris.lutece.plugins.forms.business.form.FormItemSortConfig;
import fr.paris.lutece.plugins.forms.business.form.column.FormColumnFactory;
import fr.paris.lutece.plugins.forms.business.form.column.IFormColumn;
import fr.paris.lutece.plugins.forms.business.form.column.impl.FormColumnFormResponseDateUpdate;
import fr.paris.lutece.plugins.forms.business.form.FormParameters;
import fr.paris.lutece.plugins.forms.business.form.filter.FormFilter;
import fr.paris.lutece.plugins.forms.business.form.filter.FormFilterForms;
import fr.paris.lutece.plugins.forms.business.form.panel.FormPanel;
import fr.paris.lutece.plugins.forms.business.form.panel.FormPanelFactory;
import fr.paris.lutece.plugins.forms.export.ExportServiceManager;
import fr.paris.lutece.plugins.forms.export.IFormatExport;
import fr.paris.lutece.plugins.forms.service.FormPanelConfigIdService;
import fr.paris.lutece.plugins.forms.service.FormsResourceIdService;
import fr.paris.lutece.plugins.forms.service.FormsPlugin;
import fr.paris.lutece.plugins.forms.service.MultiviewFormService;
import fr.paris.lutece.plugins.forms.util.FormsConstants;
import fr.paris.lutece.plugins.forms.web.form.FormDisplayFactory;
import fr.paris.lutece.plugins.forms.web.form.column.display.IFormColumnDisplay;
import fr.paris.lutece.plugins.forms.util.FormMultiviewFormsNameConstants;
import fr.paris.lutece.plugins.forms.web.form.filter.display.IFormFilterDisplay;
import fr.paris.lutece.plugins.forms.web.form.filter.display.impl.FormFilterDisplayEntry;
import fr.paris.lutece.plugins.forms.web.form.filter.display.impl.FormFilterDisplayForms;
import fr.paris.lutece.plugins.forms.web.form.multiview.util.FormListPositionComparator;
import fr.paris.lutece.plugins.forms.web.form.multiview.util.FormListTemplateBuilder;
import fr.paris.lutece.plugins.forms.web.form.multiview.util.MultiviewFormUtil;
import fr.paris.lutece.plugins.forms.web.form.panel.display.IFormPanelDisplay;
import fr.paris.lutece.plugins.genericattributes.business.GenAttFileItem;
import fr.paris.lutece.portal.business.file.File;
import fr.paris.lutece.portal.business.file.FileHome;
import fr.paris.lutece.portal.business.physicalfile.PhysicalFile;
import fr.paris.lutece.portal.business.physicalfile.PhysicalFileHome;
import fr.paris.lutece.portal.business.user.AdminUser;
import fr.paris.lutece.portal.service.admin.AccessDeniedException;
import fr.paris.lutece.portal.service.admin.AdminUserService;
import fr.paris.lutece.portal.service.plugin.PluginService;
import fr.paris.lutece.portal.service.rbac.RBACResource;
import fr.paris.lutece.portal.service.rbac.RBACService;
import fr.paris.lutece.portal.service.security.AccessLoggerConstants;
import fr.paris.lutece.portal.service.security.ISecurityTokenService;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import fr.paris.lutece.portal.web.LocalVariables;
import fr.paris.lutece.portal.service.upload.MultipartItem;
import fr.paris.lutece.portal.util.mvc.admin.annotations.Controller;
import fr.paris.lutece.portal.web.cdi.mvc.Models;
import fr.paris.lutece.portal.util.mvc.commons.annotations.Action;
import fr.paris.lutece.portal.util.mvc.commons.annotations.View;
import fr.paris.lutece.portal.service.template.HtmlMarkup;
import fr.paris.lutece.util.filesystem.FileSystemUtil;
import fr.paris.lutece.util.html.AbstractPaginator;
import fr.paris.lutece.util.json.JsonResponse;
import fr.paris.lutece.util.json.JsonUtil;
import fr.paris.lutece.util.url.UrlItem;
import org.apache.commons.lang3.math.NumberUtils;

/**
 * Controller which manage the multiview of responses of all Forms
 */
@SessionScoped
@Named
@Controller( controllerJsp = "MultiviewForms.jsp", controllerPath = "jsp/admin/plugins/forms/", right = "FORMS_MULTIVIEW" )
public class MultiviewFormsJspBean extends AbstractJspBean
{
    private static final Logger LOGGER = LogManager.getLogger( );
    // Generated serial UID
    private static final long serialVersionUID = 2122079505317782087L;

    // Actions
    private static final String ACTION_EXPORT_RESPONSES = "doExportResponses";
    private static final String ACTION_SAVE_MULTIVIEW_CONFIG = "doSaveMultiviewConfig";
    private static final String ACTION_REORDER_COLUMNS = "doReorderMultiviewColumns";

    // Json responses
    private static final String RESPONSE_SUCCESS = "SUCCESS";
    private static final String RESPONSE_ERROR = "ERROR";
    private static final String JSON_KEY_STATUS = "status";
    private static final String JSON_KEY_TOKEN = "token";

    // Templates
    private static final String TEMPLATE_FORMS_MULTIVIEW = "admin/plugins/forms/multiview/forms_multiview.html";
    private static final String TEMPLATE_FORMS_MULTIVIEW_CONFIG = "admin/plugins/forms/multiview/forms_multiview_config.html";

    // Properties
    private static final String PROPERTY_FORMS_MULTIVIEW_PAGE_TITLE = "forms.multiviewForms.pageTitle";

    // JSP URL
    private static final String JSP_FORMS_MULTIVIEW = "jsp/admin/plugins/forms/MultiviewForms.jsp";

    // Constants
    private static final String BASE_SORT_URL_PATTERN = JSP_FORMS_MULTIVIEW + "?current_selected_panel=%s";

    // Views
    private static final String VIEW_MULTIVIEW_FORMS = "view_multiview_forms";
    private static final String VIEW_MULTIVIEW_CONFIG = "view_multiview_config";

    // Parameters
    private static final String PARAMETER_PAGE_INDEX = "page_index";
    private static final String PARAMETER_FORMAT_EXPORT = "format_export";
    private static final String PARAMETER_DISPLAY_FORMS_TITLE_COLUMN = "display_forms_title_column";
    private static final String PARAMETER_DISPLAY_FORMS_CSV_SEPARATOR = "csv_separator";
    private static final String PARAMETER_DISPLAY_FORMS_PDF_NUMBER_OF_RESPONSES_PER_FILE = "pdf_number_of_response_per_file";
    private static final String PARAMETER_DISPLAY_ASSIGNEE_COLUMN = "display_assignee_column";
    private static final String PARAMETER_CHANGE_PANEL = "change_panel";
    private static final String PARAMETER_UPLOAD_TEMPLATE_PDF = "upload_template";
    private static final String PARAMETER_DATE_FROM_SUFFIX = "_from";
    private static final String PARAMETER_DATE_TO_SUFFIX = "_to";

    // Marks
    private static final String MARK_LOCALE = "locale";
    private static final String MARK_PAGINATOR = "paginator";
    private static final String MARK_FORM_PANEL_LIST = "form_panel_list";
    private static final String MARK_CURRENT_SELECTED_PANEL = "current_selected_panel";
    private static final String MARK_FORM_FILTER_LIST = "form_filter_list";
    private static final String MARK_TABLE_TEMPLATE = "table_template";
    private static final String MARK_LIST_FORMAT_EXPORT = "format_export_list";
    private static final String MARK_LIST_UNIQUE_FILE = "listUniqueFile";
    private static final String MARK_EXPORT_SUCCESS = "export_success";
    private static final String MARK_REORDER_COLUMNS_TOKEN = "reorder_columns_token";
    private static final String MARK_EXPORT_TOKEN = "export_token";
    private static final String ERROR_TEMPLATE_PDF = "forms.multiview_config.error.templatePdf";
    private static final List<String> PDF_TEMPLATE_EXTENSIONS = List.of( ".html", ".htm", ".ftl" );
    private static final String MARK_TOKEN = "token";
    // Session variables: shared by the concurrent requests of a session (several tabs, parallel loads), the views and
    // actions that read or rebuild them are synchronized
    private String _strSelectedPanelTechnicalCode = StringUtils.EMPTY;
    private transient List<IFormColumn> _listFormColumn;
    private transient List<IFormFilterDisplay> _listFormFilterDisplay;
    private transient List<IFormColumnDisplay> _listFormColumnDisplay;
    private transient List<IFormPanelDisplay> _listFormPanelDisplay;
    private transient IFormPanelDisplay _formPanelDisplayActive;
    private transient String _strFormSelectedValue = StringUtils.EMPTY;
    private transient List<IFormPanelDisplay> _listAuthorizedFormPanelDisplay;
    // The user the columns, the filters and the panels were built for
    private transient int _nIdUser;
    
    @Inject
    @Named( "asynchronous-upload.asynchronousUploadHandler" )
    private IAsyncUploadHandler _uploadHandler;
    @Inject
    private FormColumnFactory _formColumnFactory;
    @Inject
    private TemporaryFileGeneratorService _temporaryFileGeneratorService;
    @Inject
    private ISecurityTokenService _securityTokenService;

    /**
     * Return the view with the responses of all the forms
     * 
     * @param request
     *            The request on which to retrieve informations
     * @return the view associated to the responses value of all forms
     */
    @View( value = VIEW_MULTIVIEW_FORMS, defaultView = true )
    public synchronized String getMultiviewFormsView( HttpServletRequest request )
    {
        AdminUser user = AdminUserService.getAdminUser( request );
        if ( _nIdUser != user.getUserId( ) )
        {
            // The columns, the filters and the panels depend on the rights of the user: those of another user are not used again
            _listFormFilterDisplay = null;
            _formPanelDisplayActive = null;
            _strFormSelectedValue = StringUtils.EMPTY;
            _nIdUser = user.getUserId( );
        }
        boolean bIsSessionLost = isSessionLost( );
        boolean bHasFilterParameters = hasFilterParameters( request );
        boolean bIsChangePanel = Boolean.parseBoolean( request.getParameter( PARAMETER_CHANGE_PANEL ) );
        boolean bFormSelectionChanged = hasFormSelectionChanged( request );

        if ( bIsSessionLost ||  bIsChangePanel )
        {
            initFormRelatedLists( request );
        }
        else if ( bHasFilterParameters )
        {
            for ( IFormFilterDisplay formFilterDisplay : _listFormFilterDisplay )
            {
                if ( shouldRefreshFilter( request, formFilterDisplay ) )
                {
                    formFilterDisplay.createFormParameters( request );
                }
            }
        }
        _listAuthorizedFormPanelDisplay = _listFormPanelDisplay.stream( )
                .filter( fpd -> isAuthorizedPanel( fpd, user ) )
                .collect( Collectors.toList( ) );

        if ( selectAuthorizedPanel( ) || bIsSessionLost || bIsChangePanel )
        {
            manageSelectedPanel( );
        }

        // Build the Column for the Panel and save their values for the active panel
        initiatePaginatorProperties( request );
        // A new filter gives a new list: its first page is shown (the page links carry the page index, not the filters)
        if ( bFormSelectionChanged || ( bHasFilterParameters && request.getParameter( PARAMETER_PAGE_INDEX ) == null ) )
        {
            resetCurrentPaginatorPageIndex( );
        }
        buildFormItemSortConfiguration( request );
        buildFormPanelDisplayWithData( request, getIndexStart( ), _nItemsPerPage, _formItemSortConfig );

        // Build the template of each form filter display
        if ( bIsSessionLost || bFormSelectionChanged )
        {
            for ( IFormFilterDisplay formFilterDisplay : _listFormFilterDisplay )
            {
                formFilterDisplay.buildTemplate( request, getLocale( ) );
            }
            Collections.sort( _listFormFilterDisplay, new FormListPositionComparator( ) );
        }
        else if ( bHasFilterParameters )
        {
            for ( IFormFilterDisplay formFilterDisplay : _listFormFilterDisplay )
            {
                if ( shouldRefreshFilter( request, formFilterDisplay ) )
                {
                    formFilterDisplay.buildTemplate( request, getLocale( ) );
                }
            }
            Collections.sort( _listFormFilterDisplay, new FormListPositionComparator( ) );
        }

        // Retrieve the list of all id of form response of the active FormPanelDisplay
        List<Integer> listIdFormResponse = MultiviewFormUtil.getListIdFormResponseOfFormPanel( _formPanelDisplayActive );

        // Build the model: a user without any authorized panel gets an empty list
        int nTotalItems = _formPanelDisplayActive != null ? _formPanelDisplayActive.getFormPanel( ).getTotalFormResponseItemCount( ) : 0;
        Models model = getPaginatedListModel( request, AbstractPaginator.PARAMETER_PAGE_INDEX, listIdFormResponse, buildPaginatorUrl( ), nTotalItems );

        // Get the config multiview action if the current admin user is authorized
        GlobalFormsAction multiviewConfigAction = GlobalFormsActionHome.selectGlobalFormActionByCode( FormsConstants.ACTION_FORMS_MANAGE_MULTIVIEW_CONFIG,
                FormsPlugin.getPlugin( ), request.getLocale( ) );

        if ( RBACService.isAuthorized( (RBACResource) multiviewConfigAction, GlobalFormsAction.PERMISSION_PERFORM_ACTION,
                (User) AdminUserService.getAdminUser( request ) ) )
        {
            model.put( FormsConstants.MARK_MULTIVIEW_CONFIG_ACTION, multiviewConfigAction );
        }

        GlobalFormsAction multiviewExportAction = GlobalFormsActionHome.selectGlobalFormActionByCode( FormsConstants.ACTION_FORMS_EXPORT_RESPONSES,
                FormsPlugin.getPlugin( ), request.getLocale( ) );

        if ( RBACService.isAuthorized( (RBACResource) multiviewExportAction, GlobalFormsAction.PERMISSION_PERFORM_ACTION,
                (User) AdminUserService.getAdminUser( request ) ) )
        {
            model.put( FormsConstants.MARK_MULTIVIEW_EXPORT_ACTION, multiviewExportAction );
        }

        model.put( MARK_PAGINATOR, getPaginator( ) );
        model.put( MARK_LOCALE, getLocale( ) );
        model.put( MARK_FORM_FILTER_LIST, _listFormFilterDisplay );

        // Add the template of column to the model
        String strSortUrl = String.format( BASE_SORT_URL_PATTERN, _strSelectedPanelTechnicalCode );
        String strRedirectionDetailsBaseUrl = buildRedirectionDetailsBaseUrl( );
        String strTableTemplate = "";
        if ( _formPanelDisplayActive != null )
        {
            strTableTemplate = FormListTemplateBuilder.buildTableTemplate( _listFormColumnDisplay, _formPanelDisplayActive.getFormResponseItemList( ),
                    getLocale( ), strRedirectionDetailsBaseUrl, strSortUrl, getPaginator( ).getPageItems( ) );
        }
        model.put( MARK_TABLE_TEMPLATE, HtmlMarkup.of( strTableTemplate ) );

        // Add the list of all form panel
        model.put( MARK_FORM_PANEL_LIST, _listAuthorizedFormPanelDisplay );
        model.put( MARK_CURRENT_SELECTED_PANEL, _strSelectedPanelTechnicalCode );
        model.put( MARK_LIST_FORMAT_EXPORT, ExportServiceManager.getInstance( ).getRefListFormatExport( ) );
        // CSRF token of the drag and drop reordering of the columns, sent back by the AJAX call
        model.put( MARK_REORDER_COLUMNS_TOKEN, _securityTokenService.getToken( request, ACTION_REORDER_COLUMNS ) );
        // CSRF token of the export, sent by the export buttons with the search form
        model.put( MARK_EXPORT_TOKEN, _securityTokenService.getToken( request, ACTION_EXPORT_RESPONSES ) );

        if (request.getParameter( FormsConstants.PARAMETER_ACTION_PREFIX + ACTION_EXPORT_RESPONSES )!=null
            && model.get(MVCUtils.MARK_ERRORS)==null)
        {
            model.put(MARK_EXPORT_SUCCESS ,true );
        }

        return getPage( PROPERTY_FORMS_MULTIVIEW_PAGE_TITLE, TEMPLATE_FORMS_MULTIVIEW );
    }

    /**
     * Perform the responses export
     * 
     * @param request
     *            The HTTP request
     * @throws AccessDeniedException
     */
    @Action( value = ACTION_EXPORT_RESPONSES, securityTokenDisabled = true )
    public synchronized String doExportResponses( HttpServletRequest request ) throws AccessDeniedException
    {
        checkPostAndToken( request, ACTION_EXPORT_RESPONSES );

        GlobalFormsAction multiviewExportAction = GlobalFormsActionHome.selectGlobalFormActionByCode( FormsConstants.ACTION_FORMS_EXPORT_RESPONSES,
                FormsPlugin.getPlugin( ), request.getLocale( ) );
        AdminUser user = AdminUserService.getAdminUser( request );
        if ( !RBACService.isAuthorized( (RBACResource) multiviewExportAction, GlobalFormsAction.PERMISSION_PERFORM_ACTION, (User) user ) )
        {
            throw new AccessDeniedException( UNAUTHORIZED );
        }

        // Nothing to export yet when the columns, the filters and the panels have to be built for the user: the page shows them first
        if ( isSessionLost( ) || _nIdUser != user.getUserId( ) )
        {
            addError( "forms.export.error.filter", getLocale( ) );
            return getMultiviewFormsView( request );
        }

        boolean filteredByForm = false;
        FormFilterDisplayForms formFilter = (FormFilterDisplayForms) _listFormFilterDisplay.stream( ).filter( f -> f instanceof FormFilterDisplayForms )
                .findFirst( ).orElse( null );
        String strIdForm = "";
        if ( formFilter != null )
        {
            strIdForm = formFilter.getValue( );
            filteredByForm = StringUtils.isNotEmpty( strIdForm ) && !FormFilterDisplayForms.DEFAULT_ID_FORM.contentEquals( strIdForm );
        }

        if ( !filteredByForm )
        {
            addError( "forms.export.error.filter", getLocale( ) );
            return getMultiviewFormsView( request );
        }

        IFormatExport formatExport = ExportServiceManager.getInstance( ).getFormatExport( request.getParameter( PARAMETER_FORMAT_EXPORT ) );

        if ( formatExport != null )
        {
            Form form = FormHome.findByPrimaryKey( NumberUtils.toInt( strIdForm, NumberUtils.INTEGER_MINUS_ONE ) );
            if ( form == null )
            {
                addError( "forms.export.error.filter", getLocale( ) );
                return getMultiviewFormsView( request );
            }
            // The form id comes from the request : check that the user is allowed to view its responses
            checkUserPermission( Form.RESOURCE_TYPE, String.valueOf( form.getId( ) ), FormsResourceIdService.PERMISSION_VIEW_FORM_RESPONSE, request, null );
            checkWorkgroupPermission( form, request );
            // The panel selects the exported responses
            if ( _formPanelDisplayActive == null || !isAuthorizedPanel( _formPanelDisplayActive, user ) )
            {
                throw new AccessDeniedException( UNAUTHORIZED );
            }
            // The export runs later, in another thread: it gets a copy of the filters taken now, restricted to the checked form, so that a later
            // change of the filters of the session can not change what it exports
            List<FormFilter> listFormFilter = freezeFilters( _listFormFilterDisplay, form.getId( ) );

            _temporaryFileGeneratorService.generateFile( formatExport.createFileGenerator( form.getTitle( ),
                    _formPanelDisplayActive.getFormPanel( ), _listFormColumn, listFormFilter, _formItemSortConfig ), user );
            // the responses leave the site: who asked for them and for which form
            logAdminAction( AccessLoggerConstants.EVENT_TYPE_READ, "forms.exportResponses", user, Map.of( "id_form", form.getId( ) ) );
        }
        addInfo( "forms.export.async.message", getLocale( ) );

        return getMultiviewFormsView( request );

    }

    /**
     * Copies the filters of the session for an export: the copy does not change when the session changes its filters afterwards, and its form
     * filter is set to the form whose rights were checked
     *
     * @param listFormFilterDisplay
     *            the filters of the session
     * @param nIdForm
     *            the checked form
     * @return the copies of the filters
     */
    static List<FormFilter> freezeFilters( List<IFormFilterDisplay> listFormFilterDisplay, int nIdForm )
    {
        List<FormFilter> listFormFilter = new ArrayList<>( );

        for ( IFormFilterDisplay formFilterDisplay : listFormFilterDisplay )
        {
            FormFilter formFilter = formFilterDisplay.getFormFilter( );
            FormFilter copy = ( formFilter instanceof FormFilterForms ) ? new FormFilterForms( ) : new FormFilter( );
            copy.setFormFilterConfiguration( formFilter.getFormFilterConfiguration( ) );

            FormParameters formParameters = new FormParameters( );
            Map<String, Object> mapParameters = new LinkedHashMap<>( );

            if ( formFilterDisplay instanceof FormFilterDisplayForms || formFilter instanceof FormFilterForms )
            {
                mapParameters.put( FormMultiviewFormsNameConstants.FILTER_ID_FORM, String.valueOf( nIdForm ) );
            }
            else
                if ( formFilter.getFormParameters( ) != null )
                {
                    mapParameters.putAll( formFilter.getFormParameters( ).getFormParametersMap( ) );
                    formParameters.setListUsedParametersValue( new ArrayList<>( formFilter.getFormParameters( ).getListUsedParametersValue( ) ) );
                }

            formParameters.setFormParametersMap( mapParameters );
            copy.setFormParameters( formParameters );
            listFormFilter.add( copy );
        }

        return listFormFilter;
    }

    /**
     * View the multiview config page
     * 
     * @param request
     *            The HTTP request
     * @return The multiview config page
     * @throws AccessDeniedException
     */
    @View( value = VIEW_MULTIVIEW_CONFIG )
    public String getMultiviewConfig( HttpServletRequest request ) throws AccessDeniedException
    {
        GlobalFormsAction multiviewConfigAction = GlobalFormsActionHome.selectGlobalFormActionByCode( FormsConstants.ACTION_FORMS_MANAGE_MULTIVIEW_CONFIG,
                FormsPlugin.getPlugin( ), request.getLocale( ) );
        if ( !RBACService.isAuthorized( (RBACResource) multiviewConfigAction, GlobalFormsAction.PERMISSION_PERFORM_ACTION,
                (User) AdminUserService.getAdminUser( request ) ) )
        {
            throw new AccessDeniedException( UNAUTHORIZED );
        }

        MultiviewConfig config = MultiviewConfig.getInstance( );
        
        List<MultipartItem> listUniquefileItem = new ArrayList<>();
        _uploadHandler.removeSessionFiles( request.getSession( ) );
        File fileTemplatePdf = FileHome.findByPrimaryKey(config.getIdFileTemplatePdf());
        if (fileTemplatePdf != null && fileTemplatePdf.getPhysicalFile() != null)
        {
        	PhysicalFile physicalFileTemplatePdf = PhysicalFileHome.findByPrimaryKey(fileTemplatePdf.getPhysicalFile().getIdPhysicalFile());
        	if (physicalFileTemplatePdf != null && physicalFileTemplatePdf.getValue() != null)
        	{
        		MultipartItem fileItem = new GenAttFileItem( physicalFileTemplatePdf.getValue( ), fileTemplatePdf.getTitle( ) );
    			_uploadHandler.addFileItemToUploadedFilesList( fileItem, PARAMETER_UPLOAD_TEMPLATE_PDF, request );
    			listUniquefileItem.add(fileItem);	
        	}
        }

        Models model = getRequestModel( );
        model.put( FormsConstants.MARK_MULTIVIEW_CONFIG, config );
        model.put( FormsConstants.MARK_FORM_USERASSIGNMENT_ENABLED, PluginService.isPluginEnable( "forms-userassignment" ) );
        model.put( FormsConstants.MARK_UPLOAD_HANDLER, _uploadHandler );
    	model.put( MARK_LIST_UNIQUE_FILE, listUniquefileItem );
        model.put( MARK_TOKEN, _securityTokenService.getToken( request, ACTION_SAVE_MULTIVIEW_CONFIG ) );

        return getPage( PROPERTY_FORMS_MULTIVIEW_PAGE_TITLE, TEMPLATE_FORMS_MULTIVIEW_CONFIG );
    }

    /**
     * View the multiview config page
     * 
     * @param request
     *            The HTTP request
     * @return The multiview config page
     */
    @Action( value = ACTION_SAVE_MULTIVIEW_CONFIG, securityTokenDisabled = true )
    public String doSaveMultiviewConfig( HttpServletRequest request ) throws AccessDeniedException
    {
        checkPostAndToken( request, ACTION_SAVE_MULTIVIEW_CONFIG );

        GlobalFormsAction multiviewConfigAction = GlobalFormsActionHome.selectGlobalFormActionByCode( FormsConstants.ACTION_FORMS_MANAGE_MULTIVIEW_CONFIG,
                FormsPlugin.getPlugin( ), request.getLocale( ) );
        if ( !RBACService.isAuthorized( (RBACResource) multiviewConfigAction, GlobalFormsAction.PERMISSION_PERFORM_ACTION,
                (User) AdminUserService.getAdminUser( request ) ) )
        {
            throw new AccessDeniedException( UNAUTHORIZED );
        }

        // The uploaded template is checked before anything is changed: a refused template leaves the whole configuration unchanged, the shared
        // configuration in memory included
        File fileToUpload = getTemplateFileFromRequest(request);
        if ( fileToUpload != null && !isPdfTemplate( fileToUpload ) )
        {
            // the template is rendered by FreeMarker for every PDF export: only a text template is accepted
            addError( ERROR_TEMPLATE_PDF, getLocale( ) );
            return redirectView( request, VIEW_MULTIVIEW_CONFIG );
        }

        MultiviewConfig config = MultiviewConfig.getInstance( );

        config.setCsvSeparator( request.getParameter( PARAMETER_DISPLAY_FORMS_CSV_SEPARATOR ) );
        
        String strNumberOfFormResponsesPerPdf = request.getParameter( PARAMETER_DISPLAY_FORMS_PDF_NUMBER_OF_RESPONSES_PER_FILE );
        if( StringUtils.isNotBlank( strNumberOfFormResponsesPerPdf )
                && StringUtils.isNumeric( strNumberOfFormResponsesPerPdf ) )
        {
            int numberOfFormResponsesPerPdf = Integer.parseInt(strNumberOfFormResponsesPerPdf);
            if( numberOfFormResponsesPerPdf > 0 )
            {
                config.setNumberOfFormResponsesPerPdf(numberOfFormResponsesPerPdf);
            }
        }

        String strDisplayFormColumnTitle = request.getParameter( PARAMETER_DISPLAY_FORMS_TITLE_COLUMN );
        config.setDisplayFormsTitleColumn( strDisplayFormColumnTitle != null );

        String strDisplayFormColumnAssignee = request.getParameter( PARAMETER_DISPLAY_ASSIGNEE_COLUMN );
        config.setDisplayFormsAssigneeColumn( strDisplayFormColumnAssignee != null );

        File fileFromDB = FileHome.findByPrimaryKey(config.getIdFileTemplatePdf());
        int nIdFile = FormsConstants.DEFAULT_ID_VALUE;
        if (fileFromDB != null)
        {
        	FileHome.remove(fileFromDB.getIdFile());
        }
        if (fileToUpload != null)
        {
        	nIdFile = FileHome.create( fileToUpload );
        }
        config.setIdFileTemplatePdf(nIdFile);
        
        config.save( );

        return redirectView( request, VIEW_MULTIVIEW_FORMS );
    }

    /**
     * Return the boolean which tell if the session is lost
     * 
     * @return the boolean which tell if the session is lost
     */
    private boolean isSessionLost( )
    {
        return _listFormColumn == null || _listFormFilterDisplay == null || _listFormColumnDisplay == null || _listFormPanelDisplay == null
                || _formPanelDisplayActive == null;
    }

    /**
     * Check if a parameter is already fill in session.
     * @param request the current http request
     * @return true if there is at least one filter, false is there is none.
     */
    private boolean hasFilterParameters( HttpServletRequest request )
    {
        if ( CollectionUtils.isEmpty( _listFormFilterDisplay ) )
        {
            return false;
        }

        for ( IFormFilterDisplay formFilterDisplay : _listFormFilterDisplay )
        {
            if ( hasFilterParameter( request, formFilterDisplay ) )
            {
                return true;
            }
        }

        return false;
    }

    /**
     * Check if the request has the filter
     * @param request the current http request
     * @param formFilterDisplay the filter to check
     * @return true if the filter is already in session, false if not.
     */
    private boolean hasFilterParameter( HttpServletRequest request, IFormFilterDisplay formFilterDisplay )
    {
        String strParameterName = formFilterDisplay.getParameterName( );

        return request.getParameterMap( ).containsKey( strParameterName )
                || request.getParameterMap( ).containsKey( strParameterName + PARAMETER_DATE_FROM_SUFFIX )
                || request.getParameterMap( ).containsKey( strParameterName + PARAMETER_DATE_TO_SUFFIX );
    }

    /**
     * Check whether a filter must be refreshed.
     * The first condition checks whether the request contains a value for the filter.
     * The second condition ensures that entry filters are refreshed when all their
     * values have been cleared, because browsers do not send unchecked fields.
     *
     * @param request the current request
     * @param formFilterDisplay the filter to refresh
     * @return true if the filter values and template must be refreshed
     */
    private boolean shouldRefreshFilter( HttpServletRequest request, IFormFilterDisplay formFilterDisplay )
    {
        return hasFilterParameter( request, formFilterDisplay ) || formFilterDisplay instanceof FormFilterDisplayEntry;
    }

    /**
     * Build the list of all columns, filters and forms panels and all of their display equivalents
     * 
     * @param request
     *            The request used to build the list of the forms elements
     */
    private void initFormRelatedLists( HttpServletRequest request )
    {

        List<FormPanel> listFormPanel = new FormPanelFactory( ).buildFormPanelList( );

        Integer nIdForm = null;
        try
        {
            nIdForm = Integer.parseInt( request.getParameter( FormsConstants.PARAMETER_ID_FORM ) );
        }
        catch( NumberFormatException e )
        {
            // Nothing to do
        }

        boolean changePanel = Boolean.parseBoolean( request.getParameter( PARAMETER_CHANGE_PANEL ) );
        if ( CollectionUtils.isEmpty( _listFormFilterDisplay ) || !changePanel )
        {
            _listFormColumn = _formColumnFactory.buildFormColumnList( nIdForm, request.getLocale( ), (User) AdminUserService.getAdminUser( request ) );
            List<FormFilter> listFormFilter = FormDisplayFactory.buildFormFilterList( nIdForm, _listFormColumn, request.getLocale( ),
                    (User) AdminUserService.getAdminUser( request ) );
            _listFormFilterDisplay = FormDisplayFactory.createFormFilterDisplayList( request, listFormFilter );
            _listFormColumnDisplay = FormDisplayFactory.createFormColumnDisplayList( _listFormColumn );
        }

        _listFormPanelDisplay = FormDisplayFactory.createFormPanelDisplayList( request, listFormPanel, _formPanelDisplayActive );
        for ( IFormPanelDisplay formPanelDisplay : _listFormPanelDisplay )
        {
            if ( formPanelDisplay.isActive( ) )
            {
                _formPanelDisplayActive = formPanelDisplay;
            }
        }

        _formItemSortConfig = buildDefaultFormItemSortConfig( );
    }

    /**
     * Build the default sort configuration of the form response list: most recently updated responses first
     * 
     * @return the default sort configuration
     */
    private FormItemSortConfig buildDefaultFormItemSortConfig( )
    {
        int nColumnPosition = _listFormColumnDisplay.stream( )
                .filter( columnDisplay -> columnDisplay.getFormColumn( ) instanceof FormColumnFormResponseDateUpdate )
                .map( IFormColumnDisplay::getPosition )
                .findFirst( )
                .orElse( -1 );

        return new FormItemSortConfig( nColumnPosition, FormResponseSearchItem.FIELD_DATE_UPDATE, false );
    }

    /**
     * Check that the user may view a panel
     *
     * @param formPanelDisplay
     *            the panel
     * @param user
     *            the user
     * @return true if the user may view the panel
     */
    private static boolean isAuthorizedPanel( IFormPanelDisplay formPanelDisplay, AdminUser user )
    {
        return RBACService.isAuthorized( formPanelDisplay.getFormPanel( ).getFormPanelConfiguration( ), FormPanelConfigIdService.PERMISSION_VIEW, (User) user );
    }

    /**
     * Replace the active panel by the first authorized one, or by none, when the user may not view it
     *
     * @return true if the active panel was replaced
     */
    private boolean selectAuthorizedPanel( )
    {
        if ( _formPanelDisplayActive != null && _listAuthorizedFormPanelDisplay.stream( )
                .anyMatch( fpd -> Objects.equals( fpd.getTechnicalCode( ), _formPanelDisplayActive.getTechnicalCode( ) ) ) )
        {
            return false;
        }
        if ( _formPanelDisplayActive != null )
        {
            _formPanelDisplayActive.setActive( false );
        }
        _formPanelDisplayActive = _listAuthorizedFormPanelDisplay.stream( ).findFirst( ).orElse( null );
        if ( _formPanelDisplayActive != null )
        {
            _formPanelDisplayActive.setActive( true );
        }
        return true;
    }

    /**
     * Retrieve the technical code of the selected panel and change the value of the previous selected one if it wasn't the same and reset the pagination in
     * this case
     */
    private void manageSelectedPanel( )
    {
        IFormPanelDisplay formPanelDisplay = MultiviewFormService.getInstance( ).findActiveFormPanel( _listAuthorizedFormPanelDisplay );
        if ( formPanelDisplay != null )
        {
            String strSelectedPanelTechnicalCode = formPanelDisplay.getTechnicalCode( );
            if ( StringUtils.isNotBlank( strSelectedPanelTechnicalCode ) && !_strSelectedPanelTechnicalCode.equals( strSelectedPanelTechnicalCode ) )
            {
                _strSelectedPanelTechnicalCode = strSelectedPanelTechnicalCode;
                resetCurrentPaginatorPageIndex( );
            }
        }
    }

    /**
     * Build all the form panels by building their template and retrieve the data of their columns for the given list of filter and the specified text to search
     */
    private void buildFormPanelDisplayWithData( HttpServletRequest request, int nIndexStart, int nPageSize, FormItemSortConfig sortConfig )
    {
        // Retrieve the list of all FormFilter
        List<FormFilter> listFormFilter = _listFormFilterDisplay.stream( ).map( IFormFilterDisplay::getFormFilter ).collect( Collectors.toList( ) );

        User user = AdminUserService.getAdminUser( request );

        // Check in filters if the columns list has to be fetch again
        reloadFormColumnList( listFormFilter, request.getLocale( ), AdminUserService.getAdminUser( request ) );
        if ( formSelectedAsChanged( request ) )
        {
            _strFormSelectedValue = request.getParameter( FormsConstants.PARAMETER_ID_FORM );
            reloadFormFilterList( listFormFilter, request );
            listFormFilter = _listFormFilterDisplay.stream( ).map( IFormFilterDisplay::getFormFilter ).collect( Collectors.toList( ) );
        }

        for ( IFormPanelDisplay formPanelDisplay : _listAuthorizedFormPanelDisplay )
        {
            // Retrieve the FormPanel from the FormPanelDisplay
            FormPanel formPanel = formPanelDisplay.getFormPanel( );

            // Populate the FormColumns from the information of the list of FormResponseItem
            // of the given FormPanel
            MultiviewFormService.getInstance( ).populateFormColumns( formPanel, _listFormColumn, listFormFilter, nIndexStart, nPageSize, sortConfig, user );

            // Associate for each FormColumnDisplay its FormColumnValues if the panel is
            // active
            if ( formPanelDisplay.isActive( ) )
            {
                _formPanelDisplayActive = formPanelDisplay;
            }

            // Build the template of the form list panel
            Map<String, Object> data = new HashMap<>( );
            data.put( MARK_ID_FORM, request.getParameter( PARAMETER_ID_FORM ) );
            formPanelDisplay.buildTemplate( data, getLocale( ) );
        }
    }
    

    /**
     * Build the base url to use for redirect to the page of the details of a form response
     * 
     * @return the base url to use for redirect to the details page of a form response
     */
    private String buildRedirectionDetailsBaseUrl( )
    {
        UrlItem urlRedirectionDetails = new UrlItem( MultiviewFormResponseDetailsJspBean.getMultiviewRecordDetailsBaseUrl( ) );

        if ( !CollectionUtils.isEmpty( _listFormFilterDisplay ) )
        {
            for ( IFormFilterDisplay formFilterDisplay : _listFormFilterDisplay )
            {
                // Add all the filters values
                String strFilterValue = formFilterDisplay.getValue( );
                if ( !StringUtils.isEmpty( strFilterValue ) )
                {
                    String strFilterFullName = FormsConstants.PARAMETER_URL_FILTER_PREFIX + formFilterDisplay.getParameterName( );
                    urlRedirectionDetails.addParameter( strFilterFullName, strFilterValue );
                }
            }
        }

        // Add the selected panel technical code
        urlRedirectionDetails.addParameter( FormsConstants.PARAMETER_SELECTED_PANEL, _strSelectedPanelTechnicalCode );

        // Add sort filter data to the url
        addFilterSortConfigToUrl( urlRedirectionDetails );

        return urlRedirectionDetails.getUrl( );
    }

    /**
     * Add the information for rebuild the used sort
     * 
     * @param urlRedirectionDetails
     *            The UrlItem which represent the url to use for redirect to the form response details page
     */
    private void addFilterSortConfigToUrl( UrlItem urlRedirectionDetails )
    {
        if ( _formItemSortConfig != null )
        {
            String strSortPosition = Integer.toString( _formItemSortConfig.getColumnToSortPosition( ) );
            String strAttributeName = _formItemSortConfig.getSortAttributeName( );
            String strAscSort = String.valueOf( _formItemSortConfig.isAscSort( ) );

            urlRedirectionDetails.addParameter( FormsConstants.PARAMETER_SORT_COLUMN_POSITION, strSortPosition );
            urlRedirectionDetails.addParameter( FormsConstants.PARAMETER_SORT_ATTRIBUTE_NAME, strAttributeName );
            urlRedirectionDetails.addParameter( FormsConstants.PARAMETER_SORT_ASC_VALUE, strAscSort );
        }
    }

    /**
     * Build the url to use for the pagination
     * 
     * @return the url to use for the pagination
     */
    private String buildPaginatorUrl( )
    {
        UrlItem url = new UrlItem( JSP_FORMS_MULTIVIEW );
        url.addParameter( FormsConstants.PARAMETER_CURRENT_SELECTED_PANEL, _strSelectedPanelTechnicalCode );

        return url.getUrl( );
    }

    /**
     * Return the base url of the controller for the view which display the list of reponses
     * 
     * @return the base url of the controller for the view which display the list of reponses
     */
    protected static String getMultiviewBaseViewUrl( )
    {
        return "MultiviewForms.jsp?view=" + VIEW_MULTIVIEW_FORMS;
    }

    /**
     * Persists the multiview column order sent by the drag and drop reordering of the response table columns. Called through AJAX (POST on
     * MultiviewForms.jsp) : the request holds one {@code multiview_column_order_<idQuestion>} parameter per question backing a reordered column, whose value
     * is the new order of the column, and the CSRF token issued by the multiview view. After persisting, the cached column list is rebuilt so the new order is
     * reflected on the next reload of the page.
     * <p>
     * This controller is not handled by the core CSRF filter (no {@code securityTokenEnabled}), so the token is checked here. A token can be used once : the
     * response carries a new one, which the page sends with the next reordering.
     * </p>
     *
     * <p>
     * The JSON is written here and the writer closed, instead of using {@code @ResponseBody} : MultiviewForms.jsp includes the admin header and footer after
     * the controller, which would append the HTML of the page to the JSON.
     * </p>
     *
     * @param request
     *         The Http request
     * @return null, the JSON response is written to the HTTP response : its result holds the status ( SUCCESS or ERROR ) and, when the request token was
     *         valid, the token of the next call
     */
    @Action( value = ACTION_REORDER_COLUMNS, securityTokenDisabled = true )
    public String doReorderMultiviewColumns( HttpServletRequest request )
    {
        if ( !_securityTokenService.validate( request, ACTION_REORDER_COLUMNS ) )
        {
            return writeJson( Map.of( JSON_KEY_STATUS, RESPONSE_ERROR ) );
        }
        String strNextToken = _securityTokenService.getToken( request, ACTION_REORDER_COLUMNS );

        User user = (User) AdminUserService.getAdminUser( request );
        Map<Integer, Boolean> mapCheckedForms = new HashMap<>( );

        try
        {
            for ( Map.Entry<String, String [ ]> parameter : request.getParameterMap( ).entrySet( ) )
            {
                String strParameterName = parameter.getKey( );
                String strPrefix = FormsConstants.PARAMETER_MULTIVIEW_ORDER + "_";
                if ( !strParameterName.startsWith( strPrefix ) )
                {
                    continue;
                }

                int nIdQuestion = NumberUtils.toInt( strParameterName.substring( strPrefix.length( ) ), FormsConstants.DEFAULT_ID_VALUE );
                int nOrder = NumberUtils.toInt( request.getParameter( strParameterName ), FormsConstants.DEFAULT_ID_VALUE );

                if ( nIdQuestion == FormsConstants.DEFAULT_ID_VALUE || nOrder == FormsConstants.DEFAULT_ID_VALUE )
                {
                    continue;
                }

                Question question = QuestionHome.findByPrimaryKey( nIdQuestion );
                if ( question == null )
                {
                    continue;
                }

                if ( !isAuthorizedToReorder( question, request, mapCheckedForms ) )
                {
                    throw new AccessDeniedException( StringUtils.EMPTY );
                }

                question.setMultiviewColumnOrder( nOrder );
                QuestionHome.update( question );
            }
        }
        catch( AccessDeniedException e )
        {
            return writeJson( Map.of( JSON_KEY_STATUS, RESPONSE_ERROR, JSON_KEY_TOKEN, strNextToken ) );
        }

        // Rebuild the cached column list so the new order is reflected on the next reload of the page, without resetting the active filters. The bean is
        // session scoped and only rebuilds its column list on session loss / panel change, so we force the rebuild here using the currently selected form.
        int nSelectedIdForm = NumberUtils.toInt( _strFormSelectedValue, FormsConstants.DEFAULT_ID_VALUE );
        Integer nIdForm = nSelectedIdForm != FormsConstants.DEFAULT_ID_VALUE ? nSelectedIdForm : null;
        _listFormColumn = _formColumnFactory.buildFormColumnList( nIdForm, getLocale( ), user );
        _listFormColumnDisplay = FormDisplayFactory.createFormColumnDisplayList( _listFormColumn );

        return writeJson( Map.of( JSON_KEY_STATUS, RESPONSE_SUCCESS, JSON_KEY_TOKEN, strNextToken ) );
    }

    /**
     * Writes a JSON response and closes the writer, so that nothing can be added after it
     *
     * @param result
     *         The result of the JSON response
     * @return null, the response being written
     */
    private String writeJson( Map<String, String> result )
    {
        HttpServletResponse response = LocalVariables.getResponse( );
        response.setContentType( JsonUtil.CONTENT_TYPE_JSON );
        try
        {
            ResponseBodyWriter.write( response, JsonUtil.buildJsonResponse( new JsonResponse( result ) ) );
        }
        catch( IOException e )
        {
            LOGGER.error( "Unable to write the response of the column reordering", e );
        }
        return null;
    }

    /**
     * Checks that the current admin user is allowed to modify the params of the form owning the given question. The result is cached per form id for the
     * duration of the request to avoid redundant RBAC checks.
     *
     * @param question
     *         The question whose owning form permission is checked
     * @param request
     *         The Http request
     * @param mapCheckedForms
     *         A cache of already checked form ids
     * @return {@code true} if the user is authorized, {@code false} otherwise
     */
    private boolean isAuthorizedToReorder( Question question, HttpServletRequest request, Map<Integer, Boolean> mapCheckedForms )
    {
        Step step = StepHome.findByPrimaryKey( question.getIdStep( ) );
        if ( step == null )
        {
            return false;
        }

        return mapCheckedForms.computeIfAbsent( step.getIdForm( ), id -> {
            try
            {
                checkUserPermission( Form.RESOURCE_TYPE, String.valueOf( id ), FormsResourceIdService.PERMISSION_MODIFY_PARAMS, request, null );
                return true;
            }
            catch( AccessDeniedException e )
            {
                return false;
            }
        } );
    }

    /**
     * Reload the form column list form the form filter list
     *
     * @param listFormFilter
     *            the form filter list
     */
    private void reloadFormColumnList( List<FormFilter> listFormFilter, Locale locale, User user )
    {
        for ( FormFilter filter : listFormFilter )
        {
            if ( filter instanceof FormFilterForms )
            {
                Integer nIdForm = ( (FormFilterForms) filter ).getSelectedIdForm( );

                if ( nIdForm != FormsConstants.DEFAULT_ID_VALUE )
                {
                    _listFormColumn = _formColumnFactory.buildFormColumnList( nIdForm, locale, user );
                }
                else
                {
                    _listFormColumn = _formColumnFactory.buildFormColumnList( null, locale, user );
                }

                _listFormColumnDisplay = FormDisplayFactory.createFormColumnDisplayList( _listFormColumn );
            }
        }
    }

    private void reloadFormFilterList( List<FormFilter> listFormFilter, HttpServletRequest request )
    {
        for ( FormFilter filter : listFormFilter )
        {
            if ( filter instanceof FormFilterForms )
            {
                Integer nIdForm = ( (FormFilterForms) filter ).getSelectedIdForm( );
                List<FormFilter> listFormFilterReloaded = ( nIdForm != FormsConstants.DEFAULT_ID_VALUE )
                        ? FormDisplayFactory.buildFormFilterList( nIdForm, _listFormColumn, request.getLocale( ),
                                (User) AdminUserService.getAdminUser( request ) )
                        : FormDisplayFactory.buildFormFilterList( null, _listFormColumn, request.getLocale( ),
                                (User) AdminUserService.getAdminUser( request ) );

                _listFormFilterDisplay = FormDisplayFactory.createFormFilterDisplayList( request, listFormFilterReloaded );
            }
        }
    }

    /**
     * Return true if the form selection has changed, false otherwise
     * 
     * @param request
     * @return true if the form selection has changed, false otherwise
     */
    private boolean hasFormSelectionChanged( HttpServletRequest request )
    {
        String strFormSelectedNewValue = request.getParameter( FormsConstants.PARAMETER_ID_FORM );
        return strFormSelectedNewValue != null && !strFormSelectedNewValue.equals( _strFormSelectedValue );
    }

    private boolean formSelectedAsChanged( HttpServletRequest request )
    {
        String strFormSelectedNewValue = request.getParameter( FormsConstants.PARAMETER_ID_FORM );
        boolean bIdFormHasChanged = hasFormSelectionChanged( request );
        if ( strFormSelectedNewValue != null )
        {
            _strFormSelectedValue = strFormSelectedNewValue;
        }

        return bIdFormHasChanged;
    }
    
    /**
     * Refuses an action that is not a POST with the security token of the page that sends it: this controller is not handled by the core CSRF
     * filter (no {@code securityTokenEnabled}), and its actions change the configuration shared by all the agents or generate files
     *
     * @param request
     *            the request
     * @param strAction
     *            the action
     * @throws AccessDeniedException
     *             if the request is not a POST or its token is not valid
     */
    private void checkPostAndToken( HttpServletRequest request, String strAction ) throws AccessDeniedException
    {
        if ( !"POST".equalsIgnoreCase( request.getMethod( ) ) || !_securityTokenService.validate( request, strAction ) )
        {
            throw new AccessDeniedException( UNAUTHORIZED );
        }
    }

    /**
     * Tells whether an uploaded file can be the PDF template: an HTML or FreeMarker file, in UTF-8 text
     *
     * @param file
     *            the uploaded file
     * @return true if the file can be the template
     */
    static boolean isPdfTemplate( File file )
    {
        String strName = StringUtils.lowerCase( file.getTitle( ) );

        if ( strName == null || PDF_TEMPLATE_EXTENSIONS.stream( ).noneMatch( strName::endsWith ) || file.getPhysicalFile( ) == null
                || file.getPhysicalFile( ).getValue( ) == null )
        {
            return false;
        }

        try
        {
            StandardCharsets.UTF_8.newDecoder( ).onMalformedInput( CodingErrorAction.REPORT ).onUnmappableCharacter( CodingErrorAction.REPORT )
                    .decode( ByteBuffer.wrap( file.getPhysicalFile( ).getValue( ) ) );
            return true;
        }
        catch( CharacterCodingException e )
        {
            return false;
        }
    }

    private File getTemplateFileFromRequest( HttpServletRequest request )
    {
	    	_uploadHandler.addFilesUploadedSynchronously( request, PARAMETER_UPLOAD_TEMPLATE_PDF );
	    	List<MultipartItem> listUploadedFileItems = _uploadHandler.getListUploadedFiles( PARAMETER_UPLOAD_TEMPLATE_PDF, request.getSession( ) );
        	if (CollectionUtils.isNotEmpty(listUploadedFileItems))
        	{
        		for ( MultipartItem fileItem : listUploadedFileItems )
                {
                	if (fileItem != null)
                    {
                    	File file = new File( );
                        file.setTitle( fileItem.getName( ) );
                        file.setSize( ( fileItem.getSize( ) < Integer.MAX_VALUE ) ? (int) fileItem.getSize( ) : Integer.MAX_VALUE );
                        file.setMimeType( FileSystemUtil.getMIMEType( file.getTitle( ) ) );

                        PhysicalFile physicalFile = new PhysicalFile( );
                        physicalFile.setValue( fileItem.get( ) );
                        file.setPhysicalFile( physicalFile );
                        return file;
                    }
                }
        	}
        	return null;
    }
}
