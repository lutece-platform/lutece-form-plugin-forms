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
package fr.paris.lutece.plugins.forms.service;

import fr.paris.lutece.portal.service.util.RepeatedErrorLog;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import fr.paris.lutece.plugins.forms.business.Form;
import fr.paris.lutece.plugins.forms.business.FormHome;
import fr.paris.lutece.plugins.forms.business.FormResponse;
import fr.paris.lutece.plugins.forms.business.FormResponseFilter;
import fr.paris.lutece.plugins.forms.business.FormResponseHome;
import fr.paris.lutece.portal.service.daemon.Daemon;
import jakarta.enterprise.inject.spi.CDI;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;

public class FormsBackupPurgeDaemon extends Daemon {
    private static final Logger LOGGER = LogManager.getLogger( );

    public static final String DAEMON_ID = "formsBackupPurgeDaemon";

    private static FormService _formService = CDI.current( ).select( FormService.class ).get( );

    @Override
    public void run() {

        StringBuilder lastRunlog = new StringBuilder();

        List<Form> formsList = FormHome.getFormList();
        for ( Form form : formsList)
        {
            if ( form.getBackupStoragePeriod( ) >= 0 )
            {
                purge( form, lastRunlog );
            }
        }

        setLastRunLogs( lastRunlog.toString() );
    }

    /**
     * Removes the backups of a form that are too old. A failure does not stop the purge of the other forms
     *
     * @param form
     *            the form
     * @param lastRunlog
     *            the text of the last run
     */
    private void purge( Form form, StringBuilder lastRunlog )
    {
        int nRemoved = 0;
        try
        {
            FormResponseFilter formResponseFilter = new FormResponseFilter( );
            formResponseFilter.setIdForm( List.of( form.getId( ) ) );
            formResponseFilter.setFromSave( true );
            if ( form.getBackupStoragePeriod( ) > 0 )
            {
                formResponseFilter.setAfterDateUpdate( Timestamp.valueOf( LocalDateTime.now( ).minusDays( form.getBackupStoragePeriod( ) ) ) );
            }
            for ( FormResponse formResponse : FormResponseHome.getFormResponseByFilter( formResponseFilter ) )
            {
                // a response submitted in the meantime is no longer a backup
                if ( _formService.removeFormBackup( formResponse ) )
                {
                    nRemoved++;
                }
            }
        }
        catch( RuntimeException e )
        {
            countFailed( );
            LOGGER.error( "The purge of the backups of the form {} failed after {} removal(s)", form.getId( ), nRemoved,
                    RepeatedErrorLog.withoutMessages( e ) );
        }

        if ( nRemoved > 0 )
        {
            countHandled( "form backup(s) removed", nRemoved );
            LOGGER.info( "{} backup(s) of the form {} removed (storage period: {} day(s))", nRemoved, form.getId( ), form.getBackupStoragePeriod( ) );
            lastRunlog.append( nRemoved ).append( " backup(s) removed for the form " ).append( form.getId( ) ).append( "\n" );
        }
    }
}
