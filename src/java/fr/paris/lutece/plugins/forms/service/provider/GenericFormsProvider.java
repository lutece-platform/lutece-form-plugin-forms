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
package fr.paris.lutece.plugins.forms.service.provider;

import fr.paris.lutece.portal.service.util.RepeatedErrorLog;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import jakarta.enterprise.inject.spi.CDI;
import jakarta.servlet.http.HttpServletRequest;

import fr.paris.lutece.plugins.forms.business.Form;
import fr.paris.lutece.plugins.forms.business.FormDisplay;
import fr.paris.lutece.plugins.forms.business.FormDisplayHome;
import fr.paris.lutece.plugins.forms.business.FormHome;
import fr.paris.lutece.plugins.forms.business.FormQuestionResponse;
import fr.paris.lutece.plugins.forms.business.FormQuestionResponseHome;
import fr.paris.lutece.plugins.forms.business.FormResponse;
import fr.paris.lutece.plugins.forms.business.Group;
import fr.paris.lutece.plugins.forms.business.GroupHome;
import fr.paris.lutece.plugins.forms.business.Question;
import fr.paris.lutece.plugins.forms.business.QuestionHome;
import fr.paris.lutece.plugins.forms.business.Step;
import fr.paris.lutece.plugins.forms.business.StepHome;
import fr.paris.lutece.plugins.forms.business.Transition;
import fr.paris.lutece.plugins.forms.business.TransitionHome;
import fr.paris.lutece.plugins.forms.service.entrytype.EntryTypeAutomaticFileReading;
import fr.paris.lutece.plugins.forms.service.entrytype.EntryTypeCamera;
import fr.paris.lutece.plugins.forms.service.entrytype.EntryTypeComment;
import fr.paris.lutece.plugins.forms.service.entrytype.EntryTypeFile;
import fr.paris.lutece.plugins.forms.service.entrytype.EntryTypeGalleryImage;
import fr.paris.lutece.plugins.forms.service.entrytype.EntryTypeImage;
import fr.paris.lutece.plugins.forms.util.FormsConstants;
import fr.paris.lutece.plugins.forms.web.admin.MultiviewFormResponseDetailsJspBean;
import fr.paris.lutece.plugins.forms.util.FormsUtils;
import fr.paris.lutece.plugins.genericattributes.business.Response;
import fr.paris.lutece.plugins.genericattributes.service.entrytype.EntryTypeServiceManager;
import fr.paris.lutece.plugins.genericattributes.service.entrytype.IEntryTypeService;
import fr.paris.lutece.plugins.workflowcore.service.provider.InfoMarker;
import fr.paris.lutece.portal.business.file.File;
import fr.paris.lutece.portal.business.file.FileHome;
import fr.paris.lutece.portal.business.physicalfile.PhysicalFile;
import fr.paris.lutece.portal.business.physicalfile.PhysicalFileHome;
import fr.paris.lutece.portal.service.file.FileService;
import fr.paris.lutece.portal.service.file.FileServiceException;
import fr.paris.lutece.portal.service.file.IFileStoreServiceProvider;
import fr.paris.lutece.portal.service.i18n.I18nService;
import org.apache.logging.log4j.LogManager;
import fr.paris.lutece.portal.service.util.AppPathService;
import fr.paris.lutece.portal.service.util.AppPropertiesService;
import fr.paris.lutece.util.file.FileUtil;
import fr.paris.lutece.util.url.UrlItem;

public abstract class GenericFormsProvider {
    private static final RepeatedErrorLog FILE_ERRORS = new RepeatedErrorLog( LogManager.getLogger( ) );

	// PROPERTY
	private static final String PROPERTY_EXPORT_IMAGES_IN_BASE64 = "forms.export.image.base64";
	private static final String PROPERTY_BOOKMARKS_BY_QUESTION_CODE = "forms.bookmarks.byQuestionCode";

	// MARKS
	private static final String MARK_POSITION_ITERATION = "_";
	private static final String MARK_URL_ADMIN_RESPONSE = "url_admin_forms_response_detail";
	private static final String MARK_URL_FO_RESPONSE = "url_fo_forms_response_detail";
	private static final String MARK_CREATION_DATE = "creation_date";
	private static final String MARK_UPDATE_DATE = "update_date";
	private static final String MARK_STATUS = "status";
	private static final String MARK_STATUS_UPDATE_DATE = "update_date_status";
	private static final String MARK_BASE_URL = "base_url";
	private static final String MARKER_DESCRIPTION_BASE64 = "base64";
	private static final String MARKER_FORM_TITLE = "form_title";
	private static final String MARK_URL_FO_FILES_LINK = "url_fo_forms_files_link";

	// URL PARAMETERS
	private static final String PARAMETER_VIEW_FORM_RESPONSE_DETAILS = "view_form_response_details";
	private static final String PARAMETER_VIEW_FORM_RESPONSE_DETAILS_FO = "formResponseView";
	private static final String PARAMETER_ID_FORM_RESPONSES = "id_form_response";
	private static final String PARAMETER_ID_FORM_RESPONSES_FO = "id_response";
	private static final String PARAMETER_PAGE_FORM_RESPONSE = "formsResponse";
	private static final String PARAMETER_VIEW_FORM_FILES_LINK_FO = "formFileView";

	// Infomarkers description I18n keys
	private static final String MESSAGE_I18N_DESCRIPTION = "forms.marker.provider.url.admin.detail.reponse.description";
	private static final String MESSAGE_I18N_FO_DESCRIPTION = "forms.marker.provider.url.fo.detail.reponse.description";
	private static final String MESSAGE_I18N_CREATION_DATE = "forms.marker.provider.url.detail.reponse.creation_date";
	private static final String MESSAGE_I18N_UPDATE_DATE = "forms.marker.provider.url.detail.reponse.update_date";
	private static final String MESSAGE_I18N_STATUS = "forms.marker.provider.url.detail.reponse.status";
	private static final String MESSAGE_I18N_STATUS_UPDATE_DATE = "forms.marker.provider.url.detail.reponse.status_update_date";
	private static final String MESSAGE_I18N_FORM = "forms.marker.provider.url.detail.reponse.form";
	private static final String MESSAGE_I18N_FO_FILE_LINK = "forms.marker.provider.url.fo.file.link";
	private static final String MESSAGE_I18N_GROUP_ALL_ITERATIONS = "forms.marker.provider.group.all_iterations";

	/**
     * Provides forms values as model (map), responses of iterations are merged into one FormQuestionResponse identified by the question id.
     *
     * @param formResponse
     * @param request
     * @return the model map
     */
    public static Map<String, Object> getValuesModel( FormResponse formResponse, HttpServletRequest request)
    {
        return getValuesModel( formResponse, request, true );
    }
    
    /**
     * Provides forms values as model (map). If mergeGroupedResponses is true, then responses of iterations are merged into one FormQuestionResponse identified
     * by the question id, otherwise, responses of iterations are available with their question id and iteration number. The model also holds a
     * <code>group_&lt;id&gt;</code> entry for each iterable group: the HTML of every iteration the user filled (see {@link GroupIterationsMarker}).
     *
     * @param formResponse
     * @param request
     * @param mergeGroupedResponses
     * @return the model map
     */
    public static Map<String, Object> getValuesModel( FormResponse formResponse, HttpServletRequest request, boolean mergeGroupedResponses )
	{
		Map<String, Object> model = new HashMap<>( );

		List<FormQuestionResponse> listFormQuestionResponse = FormQuestionResponseHome.getFormQuestionResponseListByFormResponse( formResponse.getId( ) );

		// Group bookmarks: computed before the loop below, which, when it merges the iterations,
		// puts the responses of every iteration into the response of the first one.
		// Marked as HTML so that FreeMarker auto-escaping keeps them as they are.
		model.putAll( GroupIterationsMarker.getMarkerModel( formResponse.getFormId( ), listFormQuestionResponse, I18nService.getDefaultLocale( ) ) );

		Boolean bExportImageBase64 = AppPropertiesService.getPropertyBoolean( PROPERTY_EXPORT_IMAGES_IN_BASE64, false);

		for ( FormQuestionResponse formQuestionResponse : listFormQuestionResponse )
		{
			IEntryTypeService entryTypeService = EntryTypeServiceManager.getEntryTypeService(formQuestionResponse.getQuestion().getEntry());

			if ( entryTypeService instanceof EntryTypeComment || entryTypeService instanceof EntryTypeImage || entryTypeService instanceof EntryTypeCamera || entryTypeService instanceof EntryTypeGalleryImage || entryTypeService instanceof EntryTypeFile || entryTypeService instanceof EntryTypeAutomaticFileReading)
			{
				List<fr.paris.lutece.plugins.genericattributes.business.Response> responses = formQuestionResponse.getEntryResponse( );
				for (int i = 0; i < responses.size(); i++)
				{
					if (responses.get(i).getFile() != null)
					{
						File file = FileHome.findByPrimaryKey( responses.get(i).getFile().getIdFile( ) );
						if (entryTypeService instanceof EntryTypeImage || entryTypeService instanceof EntryTypeCamera || entryTypeService instanceof EntryTypeGalleryImage)
						{
							// if property forms.export.image.base64 is true
							if (bExportImageBase64)
							{
								PhysicalFile physicalFile = PhysicalFileHome.findByPrimaryKey(file.getPhysicalFile().getIdPhysicalFile());
								byte[] bytes = physicalFile.getValue();
								String strBase64 = java.util.Base64.getEncoder().encodeToString(bytes);
								responses.get(i).setResponseValue(strBase64);
							}
						} else if (entryTypeService instanceof EntryTypeFile) {

							if ( file != null && file.getPhysicalFile( ) == null )
							{
								try {
									IFileStoreServiceProvider fss = CDI.current( ).select( FileService.class ).get( ).getFileStoreServiceProvider( file.getOrigin( ) );
									File storedFile = fss.getFile( file.getFileKey( ) );
									if ( storedFile == null )
									{
										throw new FileServiceException( "no file", null );
									}
									storedFile.setUrl( fss.getFileDownloadUrlFO( storedFile.getFileKey( ) ) );
									file = storedFile;
								}
								catch (FileServiceException e) {
									FILE_ERRORS.errorWithoutMessages( String.valueOf( file.getOrigin( ) ), "The file " + file.getFileKey( ) + " of the store '" + file.getOrigin( )
											+ "' cannot be read (form response " + formQuestionResponse.getIdFormResponse( ) + ")", e );
								}
							}
						}
						responses.get(i).setFile(file);
					}
				}
			}

			if ( mergeGroupedResponses )
            {
                // in case of multiple FormQuestionResponse for the same question (when there is an iteration),
                // we merge them into one FormQuestionResponse and update the marker
                String strMultipleFormQuestionResponseKey = FormsConstants.MARK_POSITION + formQuestionResponse.getQuestion( ).getId( );
                String strMultipleFormQuestionCodeResponseKey = FormsConstants.MARK_CODE + FileUtil.normalizeFileName( formQuestionResponse.getQuestion( ).getCode( ) );
                if ( model.containsKey( strMultipleFormQuestionResponseKey ) )
                {
                    FormQuestionResponse existingFormQuestionResponse = (FormQuestionResponse) model.get( strMultipleFormQuestionResponseKey );

                    List<Response> existingResponses = existingFormQuestionResponse.getEntryResponse( );
                    List<Response> newResponses = formQuestionResponse.getEntryResponse( );
                    List<Response> allResponses = new ArrayList<>( );

                    allResponses.addAll( existingResponses );
                    allResponses.addAll( newResponses );

                    existingFormQuestionResponse.setEntryResponse( allResponses );
                    model.replace( strMultipleFormQuestionResponseKey, existingFormQuestionResponse );
                    model.replace( strMultipleFormQuestionCodeResponseKey, existingFormQuestionResponse );
                }
                else
                {
                    model.put( strMultipleFormQuestionResponseKey, formQuestionResponse );
                    model.put( strMultipleFormQuestionCodeResponseKey, formQuestionResponse );
                }
            }
            else
            {
                String strFormQuestionResponseKey = FormsConstants.MARK_POSITION + formQuestionResponse.getQuestion( ).getId( );
                String strIteratedFormQuestionResponseKey = strFormQuestionResponseKey + MARK_POSITION_ITERATION
                        + formQuestionResponse.getQuestion( ).getIterationNumber( );
                model.put( strFormQuestionResponseKey, formQuestionResponse );
                model.put( strIteratedFormQuestionResponseKey, formQuestionResponse );

                String strFormQuestionCodeResponseKey = FormsConstants.MARK_CODE + FileUtil.normalizeFileName( formQuestionResponse.getQuestion( ).getCode( ) );
                String strIteratedFormQuestionCodeResponseKey = strFormQuestionCodeResponseKey + MARK_POSITION_ITERATION
                        + formQuestionResponse.getQuestion( ).getIterationNumber( );
                model.put( strFormQuestionCodeResponseKey, formQuestionResponse );
                model.put( strIteratedFormQuestionCodeResponseKey, formQuestionResponse );
            }
		}

		// Additional markers
		model.put( MARKER_DESCRIPTION_BASE64, bExportImageBase64 );
		model.put( MARK_CREATION_DATE, formResponse.getCreation( )  );
		model.put( MARK_UPDATE_DATE, formResponse.getUpdate( ) );
		model.put( MARK_STATUS, formResponse.isPublished( ) );
		model.put( MARK_STATUS_UPDATE_DATE, formResponse.getUpdateStatus( )  );
		model.put( MARKER_FORM_TITLE, FormHome.findByPrimaryKey( formResponse.getFormId( ) ).getTitle( ) );

		// request may be null in case of daemon execution
		if ( request != null )
		{
			model.put( MARK_BASE_URL, AppPathService.getBaseUrl( request ) );

			UrlItem adminUrl = new UrlItem( AppPathService.getAdminProdUrl( request ) + MultiviewFormResponseDetailsJspBean.CONTROLLER_JSP_NAME_WITH_PATH );
			adminUrl.addParameter( FormsConstants.PARAMETER_TARGET_VIEW, PARAMETER_VIEW_FORM_RESPONSE_DETAILS );
			adminUrl.addParameter( PARAMETER_ID_FORM_RESPONSES, formResponse.getId( ) );
			model.put( MARK_URL_ADMIN_RESPONSE, adminUrl.getUrl( )  );

			UrlItem url = new UrlItem( AppPathService.getProdUrl( request ) + AppPathService.getPortalUrl( ) );
			url.addParameter( FormsConstants.PARAMETER_PAGE, PARAMETER_PAGE_FORM_RESPONSE );
			url.addParameter( FormsConstants.PARAMETER_TARGET_VIEW, PARAMETER_VIEW_FORM_RESPONSE_DETAILS_FO );
			url.addParameter( PARAMETER_ID_FORM_RESPONSES_FO, formResponse.getId( ) );
			model.put( MARK_URL_FO_RESPONSE, url.getUrl( ) );

			UrlItem urlFilesLinkFo = new UrlItem( AppPathService.getProdUrl( request ) + AppPathService.getPortalUrl( ) );
			urlFilesLinkFo.addParameter( FormsConstants.PARAMETER_PAGE, PARAMETER_PAGE_FORM_RESPONSE );
			urlFilesLinkFo.addParameter( FormsConstants.PARAMETER_TARGET_VIEW, PARAMETER_VIEW_FORM_FILES_LINK_FO );
			urlFilesLinkFo.addParameter( PARAMETER_ID_FORM_RESPONSES_FO, formResponse.getId( ) );
			model.put( MARK_URL_FO_FILES_LINK, urlFilesLinkFo.getUrl( ) );
		}

		return model;
	}

	/**
	 * Get the question titles as model, for the given form
	 *
	 * @param form
	 *            The form
	 * @return the map of markers
	 */
	public static Map<String, Object> getTitlesModel( Form form)
	{
		Map<String, Object> model = new HashMap<>( );
		boolean bByQuestionCodes = AppPropertiesService.getPropertyBoolean( PROPERTY_BOOKMARKS_BY_QUESTION_CODE, true );

		if (form != null )
		{
			List<Question> listFormQuestions = QuestionHome.getListQuestionByIdForm( form.getId( ) );

			for ( Question formQuestion : listFormQuestions )
			{
			    if (bByQuestionCodes)
			    {
			        model.put( FormsConstants.MARK_CODE + formQuestion.getCode( ), formQuestion.getTitle( ) );
			    } else
			    {
			        model.put( FormsConstants.MARK_POSITION + formQuestion.getId( ), formQuestion.getTitle( ) );
			    }
			}
		}

		return model;
	}

    /**
     * Get the reference list of available InfoMarkers. By default, the markers are base on the question codes, you can use question ids by setting the config
     * property forms.bookmarks.byQuestionCode to false.
     *
     * @param form
     *            The form
     * @return the collection of the Markers
     */
	public static Collection<InfoMarker> getProviderMarkerDescriptions( Form form )
	{
		Collection<InfoMarker> descriptionMarkersList = new ArrayList<>( );
		boolean bByQuestionCodes = AppPropertiesService.getPropertyBoolean( PROPERTY_BOOKMARKS_BY_QUESTION_CODE, true );

		if ( form != null )
		{

			List<Step> listSteps = StepHome.getStepsListByForm( form.getId() );
			List<Transition> listTransitions = TransitionHome.getTransitionsListFromForm( form.getId() );
			listSteps = FormsUtils.sortStepsWithTransitions( listSteps, listTransitions );

			for ( Step step : listSteps ){
				List<FormDisplay> listFormDisplay = FormDisplayHome.getFormDisplayListByParent( step.getId(), 0 );
				listFormDisplay.sort( Comparator.comparingInt( FormDisplay::getDisplayOrder ) );

				for ( FormDisplay composite : listFormDisplay )
				{
					if( FormsConstants.MARK_QUESTION.equals( composite.getCompositeType() ) )
					{
						descriptionMarkersList.addAll( buildMarkerForQuestion( QuestionHome.findByPrimaryKey( composite.getCompositeId() ) , null, bByQuestionCodes ));
					}
					else if( FormsConstants.MARK_GROUP.equals(composite.getCompositeType()) )
					{
						descriptionMarkersList.addAll( buildMarkersForGroup( composite, bByQuestionCodes ) );
					}
				}
			}
		}

		InfoMarker markerAdminURl = new InfoMarker( MARK_URL_ADMIN_RESPONSE );
		markerAdminURl.setDescription( MESSAGE_I18N_DESCRIPTION );
		InfoMarker markerFoUrl = new InfoMarker( MARK_URL_FO_RESPONSE );
		markerFoUrl.setDescription( MESSAGE_I18N_FO_DESCRIPTION );
		InfoMarker creationDateMarker = new InfoMarker( MARK_CREATION_DATE );
		creationDateMarker.setDescription( MESSAGE_I18N_CREATION_DATE );
		InfoMarker updateDateMarker = new InfoMarker( MARK_UPDATE_DATE );
		updateDateMarker.setDescription( MESSAGE_I18N_UPDATE_DATE );
		InfoMarker statusMarker = new InfoMarker( MARK_STATUS );
		statusMarker.setDescription( MESSAGE_I18N_STATUS );
		InfoMarker updateStatusDateMarker = new InfoMarker( MARK_STATUS_UPDATE_DATE );
		updateStatusDateMarker.setDescription( MESSAGE_I18N_STATUS_UPDATE_DATE );
		InfoMarker formTitleMarker = new InfoMarker( MARKER_FORM_TITLE );
		formTitleMarker.setDescription( MESSAGE_I18N_FORM );
		InfoMarker markerFoFileUrl = new InfoMarker( MARK_URL_FO_FILES_LINK );
		markerFoFileUrl.setDescription( MESSAGE_I18N_FO_FILE_LINK );

		descriptionMarkersList.add( markerAdminURl );
		descriptionMarkersList.add( markerFoUrl );
		descriptionMarkersList.add( creationDateMarker );
		descriptionMarkersList.add( updateDateMarker );
		descriptionMarkersList.add( statusMarker );
		descriptionMarkersList.add( updateStatusDateMarker );
		descriptionMarkersList.add( formTitleMarker );
		descriptionMarkersList.add( markerFoFileUrl );

		return descriptionMarkersList;
	}

	/**
	 * Builds the markers of a group: the group bookmark when the group can be repeated, then the markers of its questions and of its sub-groups, in their
	 * display order
	 *
	 * @param groupDisplay
	 *            the display of the group
	 * @param useQuestionCodes
	 *            true to name the question markers after the question codes
	 * @return the markers
	 */
	private static Collection<InfoMarker> buildMarkersForGroup( FormDisplay groupDisplay, boolean useQuestionCodes )
	{
		Collection<InfoMarker> descriptionMarkersList = new ArrayList<>( );
		List<FormDisplay> listChildDisplay = FormDisplayHome.getFormDisplayListByParent( groupDisplay.getStepId( ), groupDisplay.getId( ) );
		listChildDisplay.sort( Comparator.comparingInt( FormDisplay::getDisplayOrder ) );

		Group group = GroupHome.findByPrimaryKey( groupDisplay.getCompositeId( ) );
		boolean bIterable = GroupIterationsMarker.isIterable( group, listChildDisplay );

		if ( bIterable )
		{
			// every iteration of the group, whatever their number
			InfoMarker groupMarker = new InfoMarker( GroupIterationsMarker.MARK_GROUP_ITERATIONS + group.getId( ) );
			groupMarker.setDescription( I18nService.getLocalizedString( MESSAGE_I18N_GROUP_ALL_ITERATIONS, new Object[] { group.getTitle( ) },
					I18nService.getDefaultLocale( ) ) );
			descriptionMarkersList.add( groupMarker );
		}

		for ( FormDisplay childDisplay : listChildDisplay )
		{
			if ( FormsConstants.MARK_QUESTION.equals( childDisplay.getCompositeType( ) ) )
			{
				// a group that is not repeated has a single marker by question
				descriptionMarkersList.addAll( buildMarkerForQuestion( QuestionHome.findByPrimaryKey( childDisplay.getCompositeId( ) ), bIterable ? group : null,
						useQuestionCodes ) );
			}
			else if ( FormsConstants.MARK_GROUP.equals( childDisplay.getCompositeType( ) ) )
			{
				descriptionMarkersList.addAll( buildMarkersForGroup( childDisplay, useQuestionCodes ) );
			}
		}
		return descriptionMarkersList;
	}

	private static Collection<InfoMarker> buildMarkerForQuestion(Question question, Group group, boolean useQuestionCodes)
	{
		Collection<InfoMarker> descriptionMarkersList = new ArrayList<>( );

		if( group == null || group.getIterationMax() == 1 )
		{
			InfoMarker marker = useQuestionCodes ? new InfoMarker( FormsConstants.MARK_CODE + FileUtil.normalizeFileName( question.getCode( ) ) ) : new InfoMarker( FormsConstants.MARK_POSITION + question.getId( ) );
			marker.setDescription( question.getTitle( ) );
			descriptionMarkersList.add(marker);
		}
		else
		{
			for (int i = 0 ; i < group.getIterationMax(); i++ )
			{
				InfoMarker marker = useQuestionCodes ? new InfoMarker( FormsConstants.MARK_CODE + FileUtil.normalizeFileName( question.getCode( ) ) + MARK_POSITION_ITERATION + i ) : new InfoMarker( FormsConstants.MARK_POSITION + question.getId( ) + MARK_POSITION_ITERATION + i );
				marker.setDescription( question.getTitle( ) + " " + ( i + 1 ) );
				descriptionMarkersList.add(marker);
			}
		}
		return descriptionMarkersList;
	}

}
