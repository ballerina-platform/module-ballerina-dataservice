/*
 * Copyright (c) 2026, WSO2 LLC. (http://www.wso2.com).
 *
 * WSO2 LLC. licenses this file to you under the Apache License,
 * Version 2.0 (the "License"); you may not use this file except
 * in compliance with the License.
 * You may obtain a copy of the License at
 *
 *    http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing,
 * software distributed under the License is distributed on an
 * "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 * KIND, either express or implied. See the License for the
 * specific language governing permissions and limitations
 * under the License.
 */

package io.ballerina.lib.dataservice;

import io.ballerina.runtime.api.creators.TypeCreator;
import io.ballerina.runtime.api.creators.ValueCreator;
import io.ballerina.runtime.api.types.Field;
import io.ballerina.runtime.api.types.RecordType;
import io.ballerina.runtime.api.types.Type;
import io.ballerina.runtime.api.types.TypeTags;
import io.ballerina.runtime.api.utils.StringUtils;
import io.ballerina.runtime.api.utils.TypeUtils;
import io.ballerina.runtime.api.values.BArray;
import io.ballerina.runtime.api.values.BMap;
import io.ballerina.runtime.api.values.BString;
import io.ballerina.runtime.api.values.BTypedesc;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Builds the persist target type of a read that names its fields.
 */
public final class TargetTypes {

    private static final BString NAME = StringUtils.fromString("name");
    private static final BString KEY = StringUtils.fromString("key");
    private static final BString FIELD = StringUtils.fromString("field");
    private static final BString MANY = StringUtils.fromString("many");
    private static final BString FIELDS = StringUtils.fromString("fields");
    private static final BString RELATIONS = StringUtils.fromString("relations");
    private static final BString TARGET = StringUtils.fromString("target");
    private static final BString TARGET_FIELDS = StringUtils.fromString("targetFields");
    // `ballerinax/persist.sql` tells the types built here by this prefix and creates their values itself.
    private static final String TYPE_PREFIX = "$anon$DataserviceDynamicRec$";

    private TargetTypes() {
    }

    /**
     * Builds a record type with the key fields and the named fields of an entity, and a record type of the same
     * kind for each to-one relation that is named.
     *
     * @param entity     the entity description
     * @param fields     the field names, each a field, a relation or `relation.field`
     * @param targetType the persist type of the entity with every field optional
     * @return the type with the selected fields of `targetType`
     */
    public static BTypedesc toTargetType(BMap<?, ?> entity, BArray fields, BTypedesc targetType) {
        RecordType type = (RecordType) TypeUtils.getImpliedType(targetType.getDescribingType());
        List<String> names = List.of(fields.getStringArray());
        Map<String, Field> related = new LinkedHashMap<>();
        Set<String> selected = new HashSet<>(names);
        BArray relations = entity.getArrayValue(RELATIONS);
        for (int i = 0; i < relations.size(); i++) {
            BMap<?, ?> relation = (BMap<?, ?>) relations.get(i);
            String name = relation.getStringValue(FIELD).getValue();
            Field field = type.getFields().get(name);
            if (relation.getBooleanValue(MANY) || field == null) {
                continue;
            }
            Type fieldType = TypeUtils.getImpliedType(field.getFieldType());
            Set<String> relatedNames = relatedNames(names, name, relation.getMapValue(TARGET));
            if (relatedNames.isEmpty() || fieldType.getTag() != TypeTags.RECORD_TYPE_TAG) {
                continue;
            }
            // The persist client tells a missing related record from an empty one by the fields that link them.
            selected.addAll(List.of(relation.getArrayValue(FIELDS).getStringArray()));
            relatedNames.addAll(List.of(relation.getArrayValue(TARGET_FIELDS).getStringArray()));
            RecordType relatedType = select((RecordType) fieldType, relation.getMapValue(TARGET), relatedNames,
                    Map.of());
            related.put(name, TypeCreator.createField(relatedType, name, field.getFlags()));
        }
        return ValueCreator.createTypedescValue(select(type, entity, selected, related));
    }

    private static Set<String> relatedNames(List<String> names, String relation, BMap<?, ?> target) {
        Set<String> selected = new HashSet<>();
        String prefix = relation + ".";
        for (String name : names) {
            if (name.equals(relation)) {
                // A relation named alone selects every field of the related entity.
                BArray fields = target.getArrayValue(FIELDS);
                for (int i = 0; i < fields.size(); i++) {
                    selected.add(((BMap<?, ?>) fields.get(i)).getStringValue(NAME).getValue());
                }
            } else if (name.startsWith(prefix)) {
                selected.add(name.substring(prefix.length()));
            }
        }
        return selected;
    }

    private static RecordType select(RecordType type, BMap<?, ?> entity, Set<String> names,
                                     Map<String, Field> related) {
        Map<String, Field> selected = new LinkedHashMap<>();
        BArray fields = entity.getArrayValue(FIELDS);
        for (int i = 0; i < fields.size(); i++) {
            BMap<?, ?> description = (BMap<?, ?>) fields.get(i);
            String name = description.getStringValue(NAME).getValue();
            Field field = type.getFields().get(name);
            if (field != null && (description.getBooleanValue(KEY) || names.contains(name))) {
                selected.put(name, field);
            }
        }
        List<String> shape = new ArrayList<>(selected.keySet());
        related.forEach((name, field) -> shape.add(name + ":" + field.getFieldType().getName()));
        selected.putAll(related);
        // The runtime caches array types by the name of their member type, so the name tells the fields apart.
        return TypeCreator.createRecordType(TYPE_PREFIX + type.getName() + "$" + String.join(",", shape),
                type.getPackage(), type.getFlags(), selected, null, true, type.getTypeFlags());
    }
}
