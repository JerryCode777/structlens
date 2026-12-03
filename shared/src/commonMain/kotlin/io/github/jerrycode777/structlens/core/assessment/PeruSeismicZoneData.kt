package io.github.jerrycode777.structlens.core.assessment

import io.github.jerrycode777.structlens.core.domain.EngineeringReference

/*
 * ============================================================================================
 *  TEMPLATE — TO BE FILLED BY THE OWNER. EVERY VALUE IS null ON PURPOSE.
 * ============================================================================================
 *
 * Seismic zone of each province of Peru, as the national seismic design standard in force lists it.
 *
 * Nobody has verified this table yet, so it is empty and StructLens states no zone for any place.
 * It must be filled by a person who reads the standard itself, not from memory and not by a model.
 *
 * How to fill it:
 *  1. Set PERU_SEISMIC_ZONE_SOURCE to the title and the publisher of the standard the values were
 *     read from (title and publisher only; do not copy text of the standard into the repository).
 *     While it is null the whole table is ignored, whatever the values below are.
 *  2. Replace null with the zone label exactly as the standard writes it, as text: for example "2".
 *  3. Leave null wherever the standard does not give ONE zone for the WHOLE province, for example
 *     when districts of the same province are in different zones. A null is reported as "to be
 *     confirmed by the professional", which is the honest answer in that case.
 *  4. Run the tests: PeruSeismicZoneTableTest checks that the keys still match the list of provinces.
 *
 * Only labels go here. No zone factors, no accelerations, no other value of the standard.
 */

/** Title and publisher of the standard the table was verified against. Null: not verified yet. */
internal val PERU_SEISMIC_ZONE_SOURCE: EngineeringReference? = null

/** Department, then province, then the zone label; null means "not verified" or "more than one zone". */
internal val PERU_SEISMIC_ZONE_BY_PROVINCE: Map<String, Map<String, String?>> =
    mapOf(
        "Amazonas" to
            mapOf(
                "Chachapoyas" to null,
                "Bagua" to null,
                "Bongará" to null,
                "Condorcanqui" to null,
                "Luya" to null,
                "Rodríguez de Mendoza" to null,
                "Utcubamba" to null,
            ),
        "Áncash" to
            mapOf(
                "Huaraz" to null,
                "Aija" to null,
                "Antonio Raymondi" to null,
                "Asunción" to null,
                "Bolognesi" to null,
                "Carhuaz" to null,
                "Carlos Fermín Fitzcarrald" to null,
                "Casma" to null,
                "Corongo" to null,
                "Huari" to null,
                "Huarmey" to null,
                "Huaylas" to null,
                "Mariscal Luzuriaga" to null,
                "Ocros" to null,
                "Pallasca" to null,
                "Pomabamba" to null,
                "Recuay" to null,
                "Santa" to null,
                "Sihuas" to null,
                "Yungay" to null,
            ),
        "Apurímac" to
            mapOf(
                "Abancay" to null,
                "Andahuaylas" to null,
                "Antabamba" to null,
                "Aymaraes" to null,
                "Chincheros" to null,
                "Cotabambas" to null,
                "Grau" to null,
            ),
        "Arequipa" to
            mapOf(
                "Arequipa" to null,
                "Camaná" to null,
                "Caravelí" to null,
                "Castilla" to null,
                "Caylloma" to null,
                "Condesuyos" to null,
                "Islay" to null,
                "La Unión" to null,
            ),
        "Ayacucho" to
            mapOf(
                "Huamanga" to null,
                "Cangallo" to null,
                "Huanca Sancos" to null,
                "Huanta" to null,
                "La Mar" to null,
                "Lucanas" to null,
                "Parinacochas" to null,
                "Páucar del Sara Sara" to null,
                "Sucre" to null,
                "Víctor Fajardo" to null,
                "Vilcas Huamán" to null,
            ),
        "Cajamarca" to
            mapOf(
                "Cajamarca" to null,
                "Cajabamba" to null,
                "Celendín" to null,
                "Chota" to null,
                "Contumazá" to null,
                "Cutervo" to null,
                "Hualgayoc" to null,
                "Jaén" to null,
                "San Ignacio" to null,
                "San Marcos" to null,
                "San Miguel" to null,
                "San Pablo" to null,
                "Santa Cruz" to null,
            ),
        "Callao" to
            mapOf(
                "Callao" to null,
            ),
        "Cusco" to
            mapOf(
                "Cusco" to null,
                "Acomayo" to null,
                "Anta" to null,
                "Calca" to null,
                "Canas" to null,
                "Canchis" to null,
                "Chumbivilcas" to null,
                "Espinar" to null,
                "La Convención" to null,
                "Paruro" to null,
                "Paucartambo" to null,
                "Quispicanchi" to null,
                "Urubamba" to null,
            ),
        "Huancavelica" to
            mapOf(
                "Huancavelica" to null,
                "Acobamba" to null,
                "Angaraes" to null,
                "Castrovirreyna" to null,
                "Churcampa" to null,
                "Huaytará" to null,
                "Tayacaja" to null,
            ),
        "Huánuco" to
            mapOf(
                "Huánuco" to null,
                "Ambo" to null,
                "Dos de Mayo" to null,
                "Huacaybamba" to null,
                "Huamalíes" to null,
                "Lauricocha" to null,
                "Leoncio Prado" to null,
                "Marañón" to null,
                "Pachitea" to null,
                "Puerto Inca" to null,
                "Yarowilca" to null,
            ),
        "Ica" to
            mapOf(
                "Ica" to null,
                "Chincha" to null,
                "Nasca" to null,
                "Palpa" to null,
                "Pisco" to null,
            ),
        "Junín" to
            mapOf(
                "Huancayo" to null,
                "Chanchamayo" to null,
                "Chupaca" to null,
                "Concepción" to null,
                "Jauja" to null,
                "Junín" to null,
                "Satipo" to null,
                "Tarma" to null,
                "Yauli" to null,
            ),
        "La Libertad" to
            mapOf(
                "Trujillo" to null,
                "Ascope" to null,
                "Bolívar" to null,
                "Chepén" to null,
                "Gran Chimú" to null,
                "Julcán" to null,
                "Otuzco" to null,
                "Pacasmayo" to null,
                "Pataz" to null,
                "Sánchez Carrión" to null,
                "Santiago de Chuco" to null,
                "Virú" to null,
            ),
        "Lambayeque" to
            mapOf(
                "Chiclayo" to null,
                "Ferreñafe" to null,
                "Lambayeque" to null,
            ),
        "Lima" to
            mapOf(
                "Lima" to null,
                "Barranca" to null,
                "Cajatambo" to null,
                "Canta" to null,
                "Cañete" to null,
                "Huaral" to null,
                "Huarochirí" to null,
                "Huaura" to null,
                "Oyón" to null,
                "Yauyos" to null,
            ),
        "Loreto" to
            mapOf(
                "Maynas" to null,
                "Alto Amazonas" to null,
                "Datem del Marañón" to null,
                "Loreto" to null,
                "Mariscal Ramón Castilla" to null,
                "Putumayo" to null,
                "Requena" to null,
                "Ucayali" to null,
            ),
        "Madre de Dios" to
            mapOf(
                "Tambopata" to null,
                "Manu" to null,
                "Tahuamanu" to null,
            ),
        "Moquegua" to
            mapOf(
                "Mariscal Nieto" to null,
                "General Sánchez Cerro" to null,
                "Ilo" to null,
            ),
        "Pasco" to
            mapOf(
                "Pasco" to null,
                "Daniel Alcides Carrión" to null,
                "Oxapampa" to null,
            ),
        "Piura" to
            mapOf(
                "Piura" to null,
                "Ayabaca" to null,
                "Huancabamba" to null,
                "Morropón" to null,
                "Paita" to null,
                "Sechura" to null,
                "Sullana" to null,
                "Talara" to null,
            ),
        "Puno" to
            mapOf(
                "Puno" to null,
                "Azángaro" to null,
                "Carabaya" to null,
                "Chucuito" to null,
                "El Collao" to null,
                "Huancané" to null,
                "Lampa" to null,
                "Melgar" to null,
                "Moho" to null,
                "San Antonio de Putina" to null,
                "San Román" to null,
                "Sandia" to null,
                "Yunguyo" to null,
            ),
        "San Martín" to
            mapOf(
                "Moyobamba" to null,
                "Bellavista" to null,
                "El Dorado" to null,
                "Huallaga" to null,
                "Lamas" to null,
                "Mariscal Cáceres" to null,
                "Picota" to null,
                "Rioja" to null,
                "San Martín" to null,
                "Tocache" to null,
            ),
        "Tacna" to
            mapOf(
                "Tacna" to null,
                "Candarave" to null,
                "Jorge Basadre" to null,
                "Tarata" to null,
            ),
        "Tumbes" to
            mapOf(
                "Tumbes" to null,
                "Contralmirante Villar" to null,
                "Zarumilla" to null,
            ),
        "Ucayali" to
            mapOf(
                "Coronel Portillo" to null,
                "Atalaya" to null,
                "Padre Abad" to null,
                "Purús" to null,
            ),
    )
