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
package fr.paris.lutece.plugins.forms.util;

import org.junit.jupiter.api.Test;
import fr.paris.lutece.plugins.forms.business.Question;
import fr.paris.lutece.plugins.genericattributes.business.Entry;
import fr.paris.lutece.plugins.genericattributes.business.EntryType;
import fr.paris.lutece.plugins.genericattributes.business.Field;
import fr.paris.lutece.test.LuteceTestCase;
import fr.paris.lutece.util.ReferenceList;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.IntStream;


public class FormsEntryUtilsTest extends LuteceTestCase {
    private static final String DEFAULT_QUESTION_DESCRIPTION = "default_question_description";

    private static final int ENTRY_TYPE_TEXT_ID = 106;
    private static final String ENTRY_TYPE_TITLE = "default_entry_type_title";
    private static final String BEAN_NAME_ENTRY_TYPE_NUMBER = "forms.entryTypeNumber";
    private static final String BEAN_NAME_ENTRY_TYPE_TEXT = "forms.entryTypeText";


    @Test
    public void testCreateEntryByType() {
        List<EntryType> entryTypes = FormsEntryUtils.initListEntryType();
        EntryType entryTypeNumber = entryTypes.stream().filter( type -> BEAN_NAME_ENTRY_TYPE_NUMBER.equals( type.getBeanName( ) ) ).findFirst( ).orElse( null );
        assertNotNull(entryTypeNumber);

        Entry entryByType = FormsEntryUtils.createEntryByType(entryTypeNumber.getIdType());
        assertNotNull(entryByType);
        EntryType entryType = entryByType.getEntryType();
        assertNotNull(entryType);

        assertEquals("Nombre", entryType.getTitle());

        Entry entryByType1 = FormsEntryUtils.createEntryByType(-1);
        assertNull(entryByType1);

    }

    @Test
    public void testGetIndexFieldInTheFieldList() {
        int idx = FormsEntryUtils.getIndexFieldInTheFieldList(10, Collections.emptyList());
        assertEquals(0, idx);

        int indexFieldInTheFieldList = FormsEntryUtils.getIndexFieldInTheFieldList(2, createQuestion().getEntry().getFields());
        assertEquals(1, indexFieldInTheFieldList);

    }

    @Test
    public void testInitRefListEntryType() {
        ReferenceList referenceItems = FormsEntryUtils.initRefListEntryType();
        assertEquals(22, referenceItems.size());
    }

    @Test
    public void testInitListEntryType() {

        List<EntryType> entryTypes = FormsEntryUtils.initListEntryType();
        assertFalse(entryTypes.isEmpty());
    }

    @Test
    public void testFindFieldByCode() {

        final Question q = createQuestion();

        Field fieldByCode = FormsEntryUtils.findFieldByCode(q.getEntry(), "CODE 2");
        assertNotNull(fieldByCode);
        assertEquals("TITLE 2", fieldByCode.getTitle());
        assertEquals(2, fieldByCode.getIdField());
    }

    private Question createQuestion() {

        EntryType entryTypeText = new EntryType();
        entryTypeText.setIdType(ENTRY_TYPE_TEXT_ID);
        entryTypeText.setTitle(ENTRY_TYPE_TITLE);
        entryTypeText.setBeanName(BEAN_NAME_ENTRY_TYPE_TEXT);

        Entry entry = new Entry();
        entry.setIndexed(true);
        entry.setEntryType(entryTypeText);
        final List<Field> fields = new ArrayList<>();

        IntStream.range(1, 4).forEach(i -> {
            final Field field = new Field();
            field.setIdField(i);
            field.setCode("CODE " + i);
            field.setTitle("TITLE " + i);
            fields.add(field);
        });

        entry.setFields(fields);

        Question question = new Question();
        question.setDescription(DEFAULT_QUESTION_DESCRIPTION);
        question.setId(1);
        question.setEntry(entry);

        return question;
    }

    /**
     * Only an active type gives a new question: an unknown or inactive type (not offered by the screen) is refused
     */
    @org.junit.jupiter.api.Test
    public void testCreateEntryByTypeRefusesInactiveTypes( )
    {
        assertNull( FormsEntryUtils.createEntryByType( -1 ) );
        assertNull( FormsEntryUtils.createEntryByType( 999999 ), "unknown type" );

        for ( fr.paris.lutece.plugins.genericattributes.business.EntryType entryType : fr.paris.lutece.plugins.genericattributes.business.EntryTypeHome
                .getList( fr.paris.lutece.plugins.forms.service.FormsPlugin.PLUGIN_NAME ) )
        {
            if ( entryType.isInactive( ) )
            {
                assertNull( FormsEntryUtils.createEntryByType( entryType.getIdType( ) ), "inactive type " + entryType.getTitle( ) );
            }
            else
            {
                assertNotNull( FormsEntryUtils.createEntryByType( entryType.getIdType( ) ), "active type " + entryType.getTitle( ) );
            }
        }
    }

    /**
     * The code of a copy is question_ followed by the entry identifier, with a suffix when that code is already taken in the form
     */
    @Test
    public void testGenerateAvailableQuestionCode( )
    {
        java.util.Set<String> setCodes = new java.util.HashSet<>( List.of( "question_7", "question_7_1", "question_8" ) );

        assertEquals( "question_9", FormsEntryUtils.generateAvailableQuestionCode( 9, setCodes ) );
        assertEquals( "question_7_2", FormsEntryUtils.generateAvailableQuestionCode( 7, setCodes ) );
        org.junit.jupiter.api.Assertions.assertTrue( setCodes.contains( "question_7_2" ), "the code given is reserved" );
    }
}
