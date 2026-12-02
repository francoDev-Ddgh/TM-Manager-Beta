package com.tmp.fileadmin.core.model

/**
 * Identifica de forma inequívoca de qué "mundo" viene un archivo.
 * Es la pieza clave que nos permite, más adelante, mezclar resultados
 * de ambas fuentes (por ejemplo en la papelera unificada o en el
 * clipboard) sin perder de vista cuál backend hay que usar para
 * operar sobre ese archivo en particular.
 */
enum class FileSourceId {
    TMP,      // /data/local/tmp, vía Shizuku
    SDCARD    // /sdcard, vía MANAGE_EXTERNAL_STORAGE
}