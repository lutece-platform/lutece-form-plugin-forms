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
package fr.paris.lutece.plugins.forms.export.pdf;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.DateFormat;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import fr.paris.lutece.portal.service.util.RepeatedErrorLog;
import fr.paris.lutece.portal.service.template.HtmlMarkup;
import java.util.HashMap;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.apache.commons.collections.CollectionUtils;
import fr.paris.lutece.portal.service.html.XSSSanitizerException;
import fr.paris.lutece.portal.service.html.XSSSanitizerService;
import fr.paris.lutece.plugins.genericattributes.business.Field;
import org.apache.commons.lang3.StringUtils;

import freemarker.core.HTMLOutputFormat;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Entities.EscapeMode;
import fr.paris.lutece.plugins.forms.business.CompositeDisplayType;
import fr.paris.lutece.plugins.forms.business.FormDisplay;
import fr.paris.lutece.plugins.forms.business.FormDisplayHome;
import fr.paris.lutece.plugins.forms.business.FormQuestionResponse;
import fr.paris.lutece.plugins.forms.business.FormResponse;
import fr.paris.lutece.plugins.forms.business.FormResponseStep;
import fr.paris.lutece.plugins.forms.business.Group;
import fr.paris.lutece.plugins.forms.business.GroupHome;
import fr.paris.lutece.plugins.forms.business.MultiviewConfig;
import fr.paris.lutece.plugins.forms.business.Question;
import fr.paris.lutece.plugins.forms.business.Step;
import fr.paris.lutece.plugins.forms.business.form.FormItemSortConfig;
import fr.paris.lutece.plugins.forms.business.form.column.IFormColumn;
import fr.paris.lutece.plugins.forms.business.form.filter.FormFilter;
import fr.paris.lutece.plugins.forms.business.form.panel.FormPanel;
import fr.paris.lutece.plugins.forms.export.AbstractFileGenerator;
import fr.paris.lutece.plugins.forms.service.entrytype.EntryTypeCamera;
import fr.paris.lutece.plugins.forms.service.entrytype.EntryTypeFile;
import fr.paris.lutece.plugins.forms.service.entrytype.EntryTypeImage;
import fr.paris.lutece.plugins.forms.service.entrytype.EntryTypeTermsOfService;
import fr.paris.lutece.plugins.forms.util.FormsConstants;
import fr.paris.lutece.plugins.genericattributes.business.Entry;
import fr.paris.lutece.plugins.genericattributes.business.Response;
import fr.paris.lutece.plugins.genericattributes.service.entrytype.AbstractEntryTypeComment;
import fr.paris.lutece.plugins.genericattributes.service.entrytype.EntryTypeServiceManager;
import fr.paris.lutece.plugins.genericattributes.service.entrytype.IEntryTypeService;
import fr.paris.lutece.plugins.genericattributes.service.file.GenericAttributeFileService;
import fr.paris.lutece.plugins.html2pdf.service.PdfConverterService;
import fr.paris.lutece.plugins.html2pdf.service.PdfConverterServiceException;
import fr.paris.lutece.portal.business.file.File;
import fr.paris.lutece.portal.business.file.FileHome;
import fr.paris.lutece.portal.business.physicalfile.PhysicalFile;
import fr.paris.lutece.portal.business.physicalfile.PhysicalFileHome;
import fr.paris.lutece.portal.service.i18n.I18nService;
import fr.paris.lutece.portal.service.template.AppTemplateService;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import fr.paris.lutece.portal.service.util.AppPropertiesService;
import fr.paris.lutece.plugins.forms.business.FormQuestionResponseHome;
import fr.paris.lutece.util.file.FileUtil;
import fr.paris.lutece.util.html.HtmlTemplate;
import jakarta.enterprise.inject.spi.CDI;


public abstract class AbstractPdfFileGenerator extends AbstractFileGenerator {
    private static final Logger LOGGER = LogManager.getLogger( );
    private static final RepeatedErrorLog FILE_ERRORS = new RepeatedErrorLog( LOGGER );
    private static final int MAX_LOGGED_IDS = 20;
	
	protected static final String CONSTANT_MIME_TYPE_PDF = "application/pdf";
	protected static final String EXTENSION_PDF = ".pdf";
	protected static final String DEFAULT_TEMPLATE = "admin/plugins/forms/pdf/default_template_export_pdf.html";
	
	private static final String KEY_LABEL_YES = "portal.util.labelYes";
    private static final String KEY_LABEL_NO = "portal.util.labelNo";
    
    // markers
    private static final String MARK_PDF_CELL_LIST = "list_pdf_cell";
    private static final String MARK_FORM_TITLE = "form_title";
    private static final Pattern LINE_BREAK = Pattern.compile( "\\r\\n|\\r|\\n" );
    
    protected final String _formTitle;
	
	protected AbstractPdfFileGenerator(String fileName, String formTitle, FormPanel formPanel, List<IFormColumn> listFormColumn,
			List<FormFilter> listFormFilter, FormItemSortConfig sortConfig, String fileDescription) {
		super(fileName, formPanel, listFormColumn, listFormFilter, sortConfig, fileDescription);
		_formTitle = formTitle;
	}
	
	protected HtmlTemplate generateHtmlSingleFormResponsesFromTemplate(Map<String, Object> model, FormResponse formResponse) throws Exception
	{
		model.put( MARK_FORM_TITLE, _formTitle);
		List<PdfCell> listPdfCell = new ArrayList<>();
		listPdfCell.addAll(generateFirstFormResponseInfos(formResponse));
		listPdfCell.addAll(getPdfCellValueFormsReponse( formResponse ));
		model.put( MARK_PDF_CELL_LIST, toTemplateCells( listPdfCell ) );
		return getTemplateExportPDF(model);
	}

	protected HtmlTemplate generateHtmlMultipleFormResponsesFromTemplate(Map<String, Object> model, List<FormResponse> listFormResponse) throws Exception
	{
		model.put( MARK_FORM_TITLE, _formTitle);
		List<PdfCell> listPdfCell = new ArrayList<>();
		for (FormResponse formResponse : listFormResponse)
		{
			listPdfCell.addAll(generateFirstFormResponseInfos(formResponse));
			listPdfCell.addAll(getPdfCellValueFormsReponse( formResponse ));
		}
		model.put( MARK_PDF_CELL_LIST, toTemplateCells( listPdfCell ) );
		return getTemplateExportPDF(model);
	}
	
    /**
     * Hands the cells to the template. The value of a cell is HTML built by getResponseValue (escaped text, sanitized rich
     * text, embedded images): it is given as markup, so a template, the default one as one uploaded by an administrator,
     * writes ${pdf_cell.value} as is, while the title, group and step are escaped as any text.
     *
     * @param listPdfCell
     *            the cells
     * @return the cells as the template reads them
     */
    private static List<Map<String, Object>> toTemplateCells( List<PdfCell> listPdfCell )
    {
        List<Map<String, Object>> listCells = new ArrayList<>( );
        for ( PdfCell cell : listPdfCell )
        {
            Map<String, Object> mapCell = new HashMap<>( );
            mapCell.put( "title", cell.getTitle( ) );
            mapCell.put( "value", cell.getValue( ) == null ? null : HtmlMarkup.of( cell.getValue( ) ) );
            mapCell.put( "group", cell.getGroup( ) );
            mapCell.put( "step", cell.getStep( ) );
            mapCell.put( "formResponseNumber", cell.getFormResponseNumber( ) );
            mapCell.put( "formResponseDate", cell.getFormResponseDate( ) );
            mapCell.put( "drawable", cell.isDrawable( ) );
            listCells.add( mapCell );
        }

        return listCells;
    }

	private HtmlTemplate getTemplateExportPDF(Map<String, Object> model)
	{
		File templateFile = FileHome.findByPrimaryKey(MultiviewConfig.getInstance().getIdFileTemplatePdf());
		if (templateFile != null && templateFile.getPhysicalFile() != null)
		{
			PhysicalFile physicalTemplateFile = PhysicalFileHome.findByPrimaryKey(templateFile.getPhysicalFile().getIdPhysicalFile());
			if (physicalTemplateFile != null)
			{
				String strTemplateContent = new String(physicalTemplateFile.getValue());
				return AppTemplateService.getTemplateFromStringFtl(strTemplateContent, Locale.getDefault(), model);
			}
		}
		return AppTemplateService.getTemplate(DEFAULT_TEMPLATE, Locale.getDefault(), model);
	}

	private List<PdfCell> generateFirstFormResponseInfos(FormResponse formResponse)
	{
		List<PdfCell> pdfCells = new ArrayList<>();
		
		// form response number
		PdfCell formResponseNumberCell = new PdfCell();
		formResponseNumberCell.setFormResponseNumber(formResponse.getId());
		pdfCells.add(formResponseNumberCell);
		
		// form response update date
		PdfCell formResponseDateCell = new PdfCell();
		formResponseDateCell.setFormResponseDate(formatDateFormResponse(formResponse));
		pdfCells.add(formResponseDateCell);

		return pdfCells;
	}

	private String formatDateFormResponse(FormResponse formResponse)
	{
		if (formResponse != null && formResponse.getUpdate() != null)
		{
			DateFormat dateFormat = new SimpleDateFormat( AppPropertiesService.getProperty( FormsConstants.PROPERTY_EXPORT_FORM_DATE_CREATION_FORMAT ), Locale.getDefault( ) );
			return dateFormat.format( formResponse.getUpdate( ) );
		}
		return null;
		
	}
	
	/**
     * Gets the pdf cell value forms reponse.
     *
     * @param formresponse
     *            the formresponse
     * @return the pdf cell value forms reponse
     */
    private List<PdfCell> getPdfCellValueFormsReponse( FormResponse formresponse )
    {
        List<PdfCell> listContent = new ArrayList<>( );

        // Filters the FormResponseStep with at least one question exportable in pdf
        List<FormResponseStep> filteredList = formresponse.getSteps( ).stream( ).filter(
                frs -> frs.getQuestions( ).stream( ).map( FormQuestionResponse::getQuestion ).map( Question::getEntry ).anyMatch( Entry::isExportablePdf ) )
                .collect( Collectors.toList( ) );
        for ( FormResponseStep formResponseStep : filteredList )
        {
            listContent.addAll( createCellsForStep( formResponseStep, formresponse ) );
        }

        return listContent;
    }
    
    /**
     * Creates the cells for step.
     *
     * @param formResponseStep
     *            the form response step
     * @return the list
     */
    private List<PdfCell> createCellsForStep( FormResponseStep formResponseStep, FormResponse formResponse  )
    {
        Step step = formResponseStep.getStep( );

        List<FormDisplay> listStepFormDisplay = FormDisplayHome.getFormDisplayListByParentOrderByQuestionExportDisplayOrder( step.getId( ), 0 );

        List<PdfCell> listContent = new ArrayList<>( );
        
        // add step title
        PdfCell stepCell = new PdfCell( );
        stepCell.setStep(step.getTitle());
        listContent.add(stepCell);
        
        for ( FormDisplay formDisplay : listStepFormDisplay )
        {
            if ( CompositeDisplayType.GROUP.getLabel( ).equals( formDisplay.getCompositeType( ) ) )
            {
                List<PdfCell> listContentGroup = createCellsForGroup( formResponseStep, formDisplay, formResponse );
                listContent.addAll( listContentGroup );
            }
            else
            {
                PdfCell cell = createPdfCellNoGroup( formResponseStep, formDisplay );
                if ( cell != null )
                {
                    listContent.add( cell );
                }
            }
        }
        return listContent;
    }
    
    /**
     * Creates the cells for group.
     *
     * @param formResponseStep
     *            the form response step
     * @param formDisplay
     *            the form display
     * @return the list
     */
    private List<PdfCell> createCellsForGroup( FormResponseStep formResponseStep, FormDisplay formDisplay, FormResponse formrResponse )
    {
        List<PdfCell> listContent = new ArrayList<>( );
        
        Group group = GroupHome.findByPrimaryKey( formDisplay.getCompositeId( ) );
        String groupName = group.getTitle( );

        List<FormDisplay> listGroupDisplay = FormDisplayHome.getFormDisplayListByParentOrderByQuestionExportDisplayOrder( formResponseStep.getStep( ).getId( ), formDisplay.getId( ) );

        List<FormQuestionResponse> listFormQuestionResponse = FormQuestionResponseHome.getFormQuestionResponseListByFormResponse(formrResponse.getId());
   if(listFormQuestionResponse != null && !listFormQuestionResponse.isEmpty()) {
       for (int ite = 0; ite < listFormQuestionResponse.size(); ite++) {
           int iteration = ite + 1;
           String groupePlusIte = groupName + " (" + iteration + ")";
           PdfCell groupCell = new PdfCell();
           groupCell.setGroup(groupePlusIte);
           // if the group is not displayed yet and the group has responses, we add it to the list of cells the group is displayed only once
           boolean isGroupIterationDisplayed = false;
           for (int i = 0; i < listGroupDisplay.size(); i++) {
               PdfCell cell = createPdfCell(formResponseStep, listGroupDisplay.get(i), ite);
               if (cell != null) {
                   if (!isGroupIterationDisplayed) {
                       listContent.add(groupCell);
                       isGroupIterationDisplayed = true;
                   }
                   listContent.add(cell);
               }
           }
       }
   }
        return listContent;
    }

    /**
     * Creates the pdf cell no group.
     *
     * @param formResponseStep
     *            the form response step
     * @param formDisplay
     *            the form display
     * @return the pdf cell
     */
    private PdfCell createPdfCellNoGroup( FormResponseStep formResponseStep, FormDisplay formDisplay )
    {
        return createPdfCell( formResponseStep, formDisplay, 0 );
    }

    /**
     * Creates the pdf cell.
     *
     * @param formResponseStep
     *            the form response step
     * @param formDisplay
     *            the form display
     * @param iterationNumber
     *            the iteration number
     * @return the pdf cell
     */
    private PdfCell createPdfCell( FormResponseStep formResponseStep, FormDisplay formDisplay, int iterationNumber )
    {
        FormQuestionResponse formQuestionResponse = formResponseStep.getQuestions( ).stream( )
                .filter( fqr -> fqr.getQuestion( ).getEntry( ).isExportablePdf( ) )
                .filter( fqr -> fqr.getQuestion( ).getId( ) == formDisplay.getCompositeId( ) )
                .filter( fqr -> fqr.getQuestion( ).getIterationNumber( ) == iterationNumber ).findFirst( ).orElse( null );

        if ( formQuestionResponse != null )
        {
            String key = formQuestionResponse.getQuestion( ).getTitle( );
            List<String> listResponseValue = getResponseValue( formQuestionResponse, iterationNumber );
            if ( CollectionUtils.isNotEmpty( listResponseValue ) )
            {
                PdfCell cell = new PdfCell( );
                cell.setTitle( key );
                cell.setValue( listResponseValue.stream( ).filter( StringUtils::isNotEmpty ).collect( Collectors.joining( ";" ) ) );
                return cell;
            }
        }
        return null;
    }
    
    /**
     * Gets the response value.
     *
     * @param formQuestionResponse
     *            the form question response
     * @param iteration
     *            the iteration
     * @return the response values, as HTML: the text is escaped, an image is an img element
     */
    private List<String> getResponseValue( FormQuestionResponse formQuestionResponse, int iteration )
    {
        Entry entry = formQuestionResponse.getQuestion( ).getEntry( );

        IEntryTypeService entryTypeService = EntryTypeServiceManager.getEntryTypeService( entry );
        List<String> listResponseValue = new ArrayList<>( );
        if ( entryTypeService instanceof AbstractEntryTypeComment )
        {
            return listResponseValue;
        }

        if ( entryTypeService instanceof EntryTypeTermsOfService )
        {
            boolean aggrement = formQuestionResponse.getEntryResponse( ).stream( )
                    .filter( response -> response.getField( ).getCode( ).equals( EntryTypeTermsOfService.FIELD_AGREEMENT_CODE ) )
                    .map( Response::getResponseValue ).map( Boolean::valueOf ).findFirst( ).orElse( false );

            if ( aggrement )
            {
                listResponseValue.add( escape( I18nService.getLocalizedString( KEY_LABEL_YES, I18nService.getDefaultLocale( ) ) ) );
            }
            else
            {
                listResponseValue.add( escape( I18nService.getLocalizedString( KEY_LABEL_NO, I18nService.getDefaultLocale( ) ) ) );
            }
            return listResponseValue;

        }
        for ( Response response : formQuestionResponse.getEntryResponse( ) )
        {
            if ( response.getIterationNumber( ) != -1 && response.getIterationNumber( ) != iteration )
            {
                continue;
            }

            String strResponseValue = entryTypeService.getResponseValueForRecap( entry, null, response, I18nService.getDefaultLocale( ) );

            if ( ( entryTypeService instanceof EntryTypeImage || entryTypeService instanceof EntryTypeCamera ) && strResponseValue != null )
            {
                if ( response.getFile( ) != null )
                {
                    fr.paris.lutece.portal.business.file.File fileImage = loadResponseFile( response );
                    
                    String encoded = StringUtils.EMPTY;
                    if(fileImage != null && fileImage.getPhysicalFile() != null)
                    {
                    	encoded = Base64.getEncoder( ).encodeToString( fileImage.getPhysicalFile( ).getValue( ) );
                    }
                    listResponseValue.add( "<img src=\"data:image/jpeg;base64, " + encoded + " \" width=\"100px\" height=\"100px\" /> " );
                }
            }
            if ( entryTypeService instanceof EntryTypeFile && response.getFile( ) != null )
            {
                File fileImage = loadResponseFile( response );
                listResponseValue.add( escape( fileImage != null ? fileImage.getTitle( ) : StringUtils.EMPTY ) );
            }

            if ( strResponseValue != null )
            {
                listResponseValue.add( isRichText( entry ) ? sanitize( strResponseValue ) : escapeText( strResponseValue ) );
            }
        }

        return listResponseValue;
    }
    
    /**
     * Tells whether the answers to an entry are rich text (a text area with a rich text editor).
     *
     * @param entry
     *            the entry
     * @return true for rich text
     */
    private static boolean isRichText( Entry entry )
    {
        Field fieldRichText = entry.getFieldByCode( IEntryTypeService.FIELD_RICHTEXT );

        return fieldRichText != null && Boolean.parseBoolean( fieldRichText.getValue( ) );
    }

    /**
     * Sanitizes a rich text answer written in the HTML of a PDF cell: its formatting is kept, a script is removed, and
     * so is an image that is not embedded (data:), which the PDF renderer would fetch from the server (SSRF). It is
     * escaped when it cannot be sanitized.
     *
     * @param strHtml
     *            the answer, may be null
     * @return the sanitized HTML, null for null
     */
    private static String sanitize( String strHtml )
    {
        if ( strHtml == null )
        {
            return null;
        }
        try
        {
            Document document = Jsoup.parseBodyFragment( XSSSanitizerService.sanitize( strHtml ) );
            document.select( "img:not([src^=data:])" ).remove( );

            return document.body( ).html( );
        }
        catch( XSSSanitizerException e )
        {
            LOGGER.error( "Unable to sanitize a rich text answer of the PDF export", e );
            return escape( strHtml );
        }
    }

    /**
     * Escapes a text written in the HTML of a PDF cell, which also holds the img elements of the images.
     *
     * @param strText
     *            the text, may be null
     * @return the escaped text, null for null
     */
    private static String escape( String strText )
    {
        return strText == null ? null : HTMLOutputFormat.INSTANCE.escapePlainText( strText );
    }

    /**
     * Escapes a plain text answer written in the HTML of a PDF cell, and keeps its line breaks as br elements, as the read-only displays of the
     * answer do: HTML would collapse them into spaces.
     *
     * @param strText
     *            the text, may be null
     * @return the escaped text, null for null
     */
    static String escapeText( String strText )
    {
        return strText == null ? null : LINE_BREAK.matcher( escape( strText ) ).replaceAll( "<br>" );
    }

    protected void generatePdfFile(Path directoryFile, HtmlTemplate htmltemplate, String fileName) throws PdfConverterServiceException, IOException
    {
    	try ( OutputStream outputStream = Files.newOutputStream( directoryFile.resolve( fileName + EXTENSION_PDF ) ) )
        {
        	Document doc = Jsoup.parse( htmltemplate.getHtml( ), UTF_8 );
            doc.outputSettings( ).syntax( Document.OutputSettings.Syntax.xml );
            doc.outputSettings( ).escapeMode( EscapeMode.base.xhtml );
            doc.outputSettings( ).charset( UTF_8 );

            CDI.current( ).select( PdfConverterService.class ).get( ).getPdfBuilder( ).reset( ).withHtmlContent( doc.html( ) ).notEditable( ).render( outputStream );
        }
    }

    /**
     * Ends an export that failed: a response missing from the archive would not be seen by the agent, so nothing is delivered. The files already
     * written hold answers of the users: they are removed.
     *
     * @param directoryFile
     *            the directory of the export
     * @param listIdFormResponse
     *            the ids of the responses of the file that failed
     * @param e
     *            the error; its message may quote the name of a file, which may hold answers: it is not written nor given to the caller
     * @return the exception to throw
     */
    protected static IOException exportFailed( Path directoryFile, List<Integer> listIdFormResponse, Exception e )
    {
        // the first ones are enough to find the export: a file may group hundreds of responses
        LOGGER.error( "PDF export stopped, one of {} form response(s) cannot be generated, the first ones are {}", listIdFormResponse.size( ),
                listIdFormResponse.stream( ).limit( MAX_LOGGED_IDS ).toList( ), RepeatedErrorLog.withoutMessages( e ) );
        java.io.File [ ] files = directoryFile.toFile( ).listFiles( );
        if ( files != null )
        {
            for ( java.io.File file : files )
            {
                FileUtil.deleteFile( file );
            }
        }
        FileUtil.deleteFile( directoryFile.toFile( ) );
        return new IOException( "PDF export stopped: " + RepeatedErrorLog.describe( e ) );
    }


    /**
     * Read the file of a response through the file store provider kept with the response
     *
     * @param response
     *            the response
     * @return the file, or null if it cannot be read
     */
    protected static File loadResponseFile( Response response )
    {
        try
        {
            return CDI.current( ).select( GenericAttributeFileService.class ).get( ).load( response.getFile( ).getFileKey( ),
                    response.getFile( ).getOrigin( ) );
        }
        catch( RuntimeException e )
        {
            // the store may be down: one line for the export of thousands of files
            FILE_ERRORS.error( "read", "PDF export: the file " + response.getFile( ).getFileKey( ) + " of the answer " + response.getIdResponse( ) + " cannot be read", e );

            return null;
        }
    }
}
