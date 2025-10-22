package com.example.oknavdom.data.remote

import com.example.oknavdom.domain.model.ContactPerson
import com.google.gson.TypeAdapter
import com.google.gson.stream.JsonReader
import com.google.gson.stream.JsonToken
import com.google.gson.stream.JsonWriter

/**
 * Кастомный TypeAdapter для ContactPerson, который обрабатывает оба формата:
 * 1. Объект: {"name": "Иван", "phone": "89001234567"}
 * 2. Строка: "" или null
 * 
 * Это необходимо, потому что 1С иногда присылает contactPerson как пустую строку
 * вместо объекта, что вызывает ошибку парсинга.
 */
class ContactPersonTypeAdapter : TypeAdapter<ContactPerson>() {
    
    override fun write(out: JsonWriter, value: ContactPerson?) {
        if (value == null) {
            out.nullValue()
            return
        }
        
        out.beginObject()
        out.name("name").value(value.name)
        out.name("phone").value(value.phone)
        out.endObject()
    }
    
    override fun read(input: JsonReader): ContactPerson? {
        // Проверяем тип токена
        return when (input.peek()) {
            JsonToken.NULL -> {
                input.nextNull()
                // Возвращаем пустой объект ContactPerson вместо null
                ContactPerson(name = "", phone = "")
            }
            JsonToken.STRING -> {
                // Если это строка, считываем её и возвращаем пустой ContactPerson
                val stringValue = input.nextString()
                android.util.Log.d("ContactPersonAdapter", "Получена строка вместо объекта: '$stringValue'")
                ContactPerson(name = "", phone = "")
            }
            JsonToken.BEGIN_OBJECT -> {
                // Нормальный случай - объект
                input.beginObject()
                var name = ""
                var phone = ""
                
                while (input.hasNext()) {
                    when (input.nextName()) {
                        "name" -> {
                            if (input.peek() != JsonToken.NULL) {
                                name = input.nextString()
                            } else {
                                input.nextNull()
                            }
                        }
                        "phone" -> {
                            if (input.peek() != JsonToken.NULL) {
                                phone = input.nextString()
                            } else {
                                input.nextNull()
                            }
                        }
                        else -> input.skipValue()
                    }
                }
                
                input.endObject()
                ContactPerson(name = name, phone = phone)
            }
            else -> {
                // Неожиданный тип - пропускаем и возвращаем пустой объект
                android.util.Log.w("ContactPersonAdapter", "Неожиданный тип токена: ${input.peek()}")
                input.skipValue()
                ContactPerson(name = "", phone = "")
            }
        }
    }
}

