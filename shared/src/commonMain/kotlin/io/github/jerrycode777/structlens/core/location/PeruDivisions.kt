package io.github.jerrycode777.structlens.core.location

import io.github.jerrycode777.structlens.core.domain.searchKey

/**
 * A first-level division of Peru: one of the 24 departments or the Constitutional Province of
 * Callao. [code] is the ISO 3166-2 code without its "PE-" prefix and [provinces] are the names of
 * its provinces, the capital's province first and the rest in alphabetical order.
 */
data class PeruDepartment(
    val code: String,
    val name: String,
    val provinces: List<String>,
)

/**
 * The political division of Peru down to the province: 25 first-level divisions and 196 provinces.
 * Names only, as public facts; nothing here says anything about buildings or hazards. Names are
 * written in Spanish in every language, as they are on a map.
 */
object PeruDivisions {
    const val PROVINCE_COUNT = 196

    val departments: List<PeruDepartment> =
        listOf(
            department(
                "AMA",
                "Amazonas",
                "Chachapoyas, Bagua, Bongará, Condorcanqui, Luya, Rodríguez de Mendoza, Utcubamba",
            ),
            department(
                "ANC",
                "Áncash",
                "Huaraz, Aija, Antonio Raymondi, Asunción, Bolognesi, Carhuaz, Carlos Fermín Fitzcarrald, Casma, " +
                    "Corongo, Huari, Huarmey, Huaylas, Mariscal Luzuriaga, Ocros, Pallasca, Pomabamba, Recuay, " +
                    "Santa, Sihuas, Yungay",
            ),
            department(
                "APU",
                "Apurímac",
                "Abancay, Andahuaylas, Antabamba, Aymaraes, Chincheros, Cotabambas, Grau",
            ),
            department(
                "ARE",
                "Arequipa",
                "Arequipa, Camaná, Caravelí, Castilla, Caylloma, Condesuyos, Islay, La Unión",
            ),
            department(
                "AYA",
                "Ayacucho",
                "Huamanga, Cangallo, Huanca Sancos, Huanta, La Mar, Lucanas, Parinacochas, " +
                    "Páucar del Sara Sara, Sucre, Víctor Fajardo, Vilcas Huamán",
            ),
            department(
                "CAJ",
                "Cajamarca",
                "Cajamarca, Cajabamba, Celendín, Chota, Contumazá, Cutervo, Hualgayoc, Jaén, San Ignacio, " +
                    "San Marcos, San Miguel, San Pablo, Santa Cruz",
            ),
            department("CAL", "Callao", "Callao"),
            department(
                "CUS",
                "Cusco",
                "Cusco, Acomayo, Anta, Calca, Canas, Canchis, Chumbivilcas, Espinar, La Convención, Paruro, " +
                    "Paucartambo, Quispicanchi, Urubamba",
            ),
            department(
                "HUV",
                "Huancavelica",
                "Huancavelica, Acobamba, Angaraes, Castrovirreyna, Churcampa, Huaytará, Tayacaja",
            ),
            department(
                "HUC",
                "Huánuco",
                "Huánuco, Ambo, Dos de Mayo, Huacaybamba, Huamalíes, Lauricocha, Leoncio Prado, Marañón, " +
                    "Pachitea, Puerto Inca, Yarowilca",
            ),
            department("ICA", "Ica", "Ica, Chincha, Nasca, Palpa, Pisco"),
            department(
                "JUN",
                "Junín",
                "Huancayo, Chanchamayo, Chupaca, Concepción, Jauja, Junín, Satipo, Tarma, Yauli",
            ),
            department(
                "LAL",
                "La Libertad",
                "Trujillo, Ascope, Bolívar, Chepén, Gran Chimú, Julcán, Otuzco, Pacasmayo, Pataz, " +
                    "Sánchez Carrión, Santiago de Chuco, Virú",
            ),
            department("LAM", "Lambayeque", "Chiclayo, Ferreñafe, Lambayeque"),
            department(
                "LIM",
                "Lima",
                "Lima, Barranca, Cajatambo, Canta, Cañete, Huaral, Huarochirí, Huaura, Oyón, Yauyos",
            ),
            department(
                "LOR",
                "Loreto",
                "Maynas, Alto Amazonas, Datem del Marañón, Loreto, Mariscal Ramón Castilla, Putumayo, " +
                    "Requena, Ucayali",
            ),
            department("MDD", "Madre de Dios", "Tambopata, Manu, Tahuamanu"),
            department("MOQ", "Moquegua", "Mariscal Nieto, General Sánchez Cerro, Ilo"),
            department("PAS", "Pasco", "Pasco, Daniel Alcides Carrión, Oxapampa"),
            department(
                "PIU",
                "Piura",
                "Piura, Ayabaca, Huancabamba, Morropón, Paita, Sechura, Sullana, Talara",
            ),
            department(
                "PUN",
                "Puno",
                "Puno, Azángaro, Carabaya, Chucuito, El Collao, Huancané, Lampa, Melgar, Moho, " +
                    "San Antonio de Putina, San Román, Sandia, Yunguyo",
            ),
            department(
                "SAM",
                "San Martín",
                "Moyobamba, Bellavista, El Dorado, Huallaga, Lamas, Mariscal Cáceres, Picota, Rioja, " +
                    "San Martín, Tocache",
            ),
            department("TAC", "Tacna", "Tacna, Candarave, Jorge Basadre, Tarata"),
            department("TUM", "Tumbes", "Tumbes, Contralmirante Villar, Zarumilla"),
            department("UCA", "Ucayali", "Coronel Portillo, Atalaya, Padre Abad, Purús"),
        )

    private val byCode = departments.associateBy { it.code }
    private val byName = departments.associateBy { it.name.searchKey() }

    /** The department with this ISO 3166-2 code (without "PE-"), or null. */
    fun byCode(code: String): PeruDepartment? = byCode[code]

    /** The department with this name, ignoring case and accents, or null when it is not one. */
    fun byName(name: String?): PeruDepartment? = name?.let { byName[it.searchKey()] }

    /** Departments whose name contains [query], ignoring case and accents; all of them for a blank query. */
    fun matching(query: String): List<PeruDepartment> {
        val key = query.searchKey()
        return departments.filter { key in it.name.searchKey() }
    }

    private fun department(
        code: String,
        name: String,
        provinces: String,
    ) = PeruDepartment(code, name, provinces.split(",").map { it.trim() })
}
