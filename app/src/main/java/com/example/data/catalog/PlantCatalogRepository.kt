package com.example.data.catalog

import com.example.data.model.CommodityPriceItem
import com.example.data.model.CropCatalogItem
import com.example.data.model.DiseaseEntry
import com.example.data.model.IndonesianCity
import com.example.data.model.PathogenType
import kotlin.math.abs

object PlantCatalogRepository {

    val defaultCity = IndonesianCity(
        name = "Padang",
        province = "Sumatera Barat",
        latitude = -0.9471,
        longitude = 100.4172,
        regionGroup = "SUMATERA"
    )

    val indonesianCities: List<IndonesianCity> = listOf(
        defaultCity,
        IndonesianCity("Bukittinggi", "Sumatera Barat", -0.3056, 100.3692, "SUMATERA"),
        IndonesianCity("Solok", "Sumatera Barat", -0.7950, 100.6540, "SUMATERA"),
        IndonesianCity("Payakumbuh", "Sumatera Barat", -0.2159, 100.6334, "SUMATERA"),
        IndonesianCity("Medan", "Sumatera Utara", 3.5952, 98.6722, "SUMATERA"),
        IndonesianCity("Berastagi", "Sumatera Utara", 3.1922, 98.5089, "SUMATERA"),
        IndonesianCity("Pekanbaru", "Riau", 0.5071, 101.4478, "SUMATERA"),
        IndonesianCity("Jambi", "Jambi", -1.6101, 103.6131, "SUMATERA"),
        IndonesianCity("Palembang", "Sumatera Selatan", -2.9761, 104.7754, "SUMATERA"),
        IndonesianCity("Bandar Lampung", "Lampung", -5.3971, 105.2668, "SUMATERA"),
        IndonesianCity("Banda Aceh", "Aceh", 5.5483, 95.3238, "SUMATERA"),
        IndonesianCity("Jakarta", "DKI Jakarta", -6.2088, 106.8456, "JAWA"),
        IndonesianCity("Bogor", "Jawa Barat", -6.5971, 106.8060, "JAWA"),
        IndonesianCity("Bandung", "Jawa Barat", -6.9175, 107.6191, "JAWA"),
        IndonesianCity("Garut", "Jawa Barat", -7.2279, 107.9087, "JAWA"),
        IndonesianCity("Brebes", "Jawa Tengah", -6.8706, 109.0367, "JAWA"),
        IndonesianCity("Wonosobo", "Jawa Tengah", -7.3632, 109.9002, "JAWA"),
        IndonesianCity("Semarang", "Jawa Tengah", -6.9667, 110.4167, "JAWA"),
        IndonesianCity("Yogyakarta", "DI Yogyakarta", -7.7956, 110.3695, "JAWA"),
        IndonesianCity("Malang", "Jawa Timur", -7.9666, 112.6326, "JAWA"),
        IndonesianCity("Batu", "Jawa Timur", -7.8671, 112.5239, "JAWA"),
        IndonesianCity("Surabaya", "Jawa Timur", -7.2575, 112.7521, "JAWA"),
        IndonesianCity("Denpasar", "Bali", -8.6705, 115.2126, "BALI_NUSA"),
        IndonesianCity("Mataram", "Nusa Tenggara Barat", -8.5833, 116.1167, "BALI_NUSA"),
        IndonesianCity("Kupang", "Nusa Tenggara Timur", -10.1772, 123.6070, "BALI_NUSA"),
        IndonesianCity("Pontianak", "Kalimantan Barat", -0.0263, 109.3425, "KALIMANTAN"),
        IndonesianCity("Banjarmasin", "Kalimantan Selatan", -3.3186, 114.5944, "KALIMANTAN"),
        IndonesianCity("Samarinda", "Kalimantan Timur", -0.5022, 117.1536, "KALIMANTAN"),
        IndonesianCity("Makassar", "Sulawesi Selatan", -5.1477, 119.4327, "SULAWESI"),
        IndonesianCity("Manado", "Sulawesi Utara", 1.4748, 124.8421, "SULAWESI"),
        IndonesianCity("Palu", "Sulawesi Tengah", -0.9003, 119.8780, "SULAWESI"),
        IndonesianCity("Ambon", "Maluku", -3.6954, 128.1814, "MALUKU_PAPUA"),
        IndonesianCity("Jayapura", "Papua", -2.5916, 140.6690, "MALUKU_PAPUA")
    )

    val supportedCrops: List<CropCatalogItem> = listOf(
        CropCatalogItem(
            id = "padi",
            name = "Padi",
            latinName = "Oryza sativa",
            category = "Tanaman Pangan",
            optimalTempRange = "22–32 °C",
            optimalHumidityRange = "70–85%",
            summary = "Komoditas pangan utama Indonesia yang rentan terhadap jamur blas dan hawar daun saat kelembapan tinggi.",
            diseases = listOf(
                DiseaseEntry(
                    id = "padi_blas",
                    cropId = "padi",
                    cropName = "Padi",
                    diseaseName = "Blas Daun (Pyricularia)",
                    scientificName = "Magnaporthe oryzae",
                    pathogenType = PathogenType.JAMUR,
                    symptoms = "Bercak berbentuk belah ketupat memanjang berwarna abu-abu keputihan di tengah dengan tepi cokelat kemerahan.",
                    organicTreatment = "Aplikasi agens hayati Corynebacterium dan Trichoderma harzianum 5 g/L, serta semprotan ekstrak daun sirih.",
                    chemicalTreatment = "Fungisida berbahan aktif Trisiklazol 75 WP (1 g/L) atau Azoksistrobin + Difenokonazol sesuai dosis anjuran.",
                    preventionTips = "Gunakan sistem tanam jajar legowo, hindari pemupukan Nitrogen (Urea) berlebih, dan atur pengairan berselang.",
                    primaryVisualTrigger = "BROWN_NECROTIC"
                ),
                DiseaseEntry(
                    id = "padi_hawar",
                    cropId = "padi",
                    cropName = "Padi",
                    diseaseName = "Hawar Daun Bakteri (Kresek)",
                    scientificName = "Xanthomonas oryzae pv. oryzae",
                    pathogenType = PathogenType.BAKTERI,
                    symptoms = "Garis kebasahan dari ujung atau tepi daun yang meluas, menguning, lalu mengering menjadi abu-abu keputihan.",
                    organicTreatment = "Semprot bakterisida hayati Pseudomonas fluorescens atau ekstrak bawang putih + kunyit.",
                    chemicalTreatment = "Bakterisida berbahan aktif Tembaga Hidroksida atau Streptomisin Sulfat pada fase awal serangan.",
                    preventionTips = "Bersihkan gulma inang di pematang, tambah pupuk Kalium (KCl) untuk memperkuat jaringan daun.",
                    primaryVisualTrigger = "YELLOW_CHLOROSIS"
                ),
                DiseaseEntry(
                    id = "padi_tungro",
                    cropId = "padi",
                    cropName = "Padi",
                    diseaseName = "Penyakit Tungro",
                    scientificName = "Rice tungro bacilliform virus",
                    pathogenType = PathogenType.VIRUS,
                    symptoms = "Daun muda menguning hingga jingga dari ujung ke pangkal, tanaman kerdil dan anakan berkurang.",
                    organicTreatment = "Cabut dan musnahkan rumpun terinfeksi berat; semprot minyak mimba untuk menekan wereng hijau penular.",
                    chemicalTreatment = "Kendalikan vektor wereng hijau dengan insektisida berbahan aktif Imidakloprid atau BPMC secara bijak.",
                    preventionTips = "Tanam serempak dengan varietas tahan tungro (Inpari 32/36) dan lakukan rotasi tanaman palawija.",
                    primaryVisualTrigger = "RUST_ORANGE"
                )
            )
        ),
        CropCatalogItem(
            id = "cabai",
            name = "Cabai Merah",
            latinName = "Capsicum annuum",
            category = "Hortikultura",
            optimalTempRange = "20–30 °C",
            optimalHumidityRange = "60–75%",
            summary = "Komoditas bernilai ekonomi tinggi di Sumatera Barat dan Jawa yang peka terhadap bercak daun, antraknosa, dan virus kuning.",
            diseases = listOf(
                DiseaseEntry(
                    id = "cabai_cercospora",
                    cropId = "cabai",
                    cropName = "Cabai Merah",
                    diseaseName = "Bercak Daun Cercospora (Mata Katak)",
                    scientificName = "Cercospora capsici",
                    pathogenType = PathogenType.JAMUR,
                    symptoms = "Bercak bulat berpusat abu-abu terang dengan pinggiran cokelat tua menyerupai mata katak, daun mudah rontok.",
                    organicTreatment = "Pangkas daun terinfeksi bawah dan semprot Trichoderma sp. atau bubur Bordeaux organik setiap 7 hari.",
                    chemicalTreatment = "Fungisida kontak Mankozeb 80% WP (2 g/L) bergantian dengan Klorotalonil atau Difenokonazol.",
                    preventionTips = "Gunakan mulsa plastik perak hitam, atur jarak tanam 60x60 cm, dan siram di pangkal akar pada pagi hari.",
                    primaryVisualTrigger = "BROWN_NECROTIC"
                ),
                DiseaseEntry(
                    id = "cabai_antraknosa",
                    cropId = "cabai",
                    cropName = "Cabai Merah",
                    diseaseName = "Antraknosa (Patek)",
                    scientificName = "Colletotrichum capsici",
                    pathogenType = PathogenType.JAMUR,
                    symptoms = "Bercak melekuk melingkar cokelat kehitaman pada daun dan buah disertai massa spora jingga kemerahan saat lembap.",
                    organicTreatment = "Aplikasi ekstrak lengkuas/jahe atau biopestisida Bacillus subtilis pada tajuk dan buah muda.",
                    chemicalTreatment = "Rotasi fungisida Propineb, Azoksistrobin, atau Tembaga Oksida setiap 5–7 hari saat musim hujan.",
                    preventionTips = "Perbaiki drainase bedengan agar tidak tergenang, kumpulkan dan bakar buah busuk dari lahan.",
                    primaryVisualTrigger = "RUST_ORANGE"
                ),
                DiseaseEntry(
                    id = "cabai_gemini",
                    cropId = "cabai",
                    cropName = "Cabai Merah",
                    diseaseName = "Daun Keriting Kuning (Virus Gemini)",
                    scientificName = "Pepper yellow leaf curl virus",
                    pathogenType = PathogenType.VIRUS,
                    symptoms = "Tulang daun menguning cerah (klorosis), helai daun mengeriting ke atas dan mengecil, pertumbuhan terhambat.",
                    organicTreatment = "Pasang perangkap likat kuning untuk kutu kebul dan semprot minyak nimba + sabun kalium 3 ml/L.",
                    chemicalTreatment = "Tidak ada obat kimia langsung untuk virus; kendalikan vektor kutu kebul dengan Abamektin atau Tiametoksam.",
                    preventionTips = "Gunakan benih bebas virus, tanam tanaman penghalang (jagung) di tepi kebun, dan cukupi pupuk Kalsium + Boron.",
                    primaryVisualTrigger = "YELLOW_CHLOROSIS"
                )
            )
        ),
        CropCatalogItem(
            id = "jagung",
            name = "Jagung",
            latinName = "Zea mays",
            category = "Tanaman Pangan",
            optimalTempRange = "21–30 °C",
            optimalHumidityRange = "60–80%",
            summary = "Tanaman pangan strategis yang sering terserang penyakit bulai di fase vegetatif awal serta karat daun.",
            diseases = listOf(
                DiseaseEntry(
                    id = "jagung_bulai",
                    cropId = "jagung",
                    cropName = "Jagung",
                    diseaseName = "Penyakit Bulai (Downy Mildew)",
                    scientificName = "Peronosclerospora maydis",
                    pathogenType = PathogenType.JAMUR,
                    symptoms = "Garis-garis klorotik kuning memanjang sejajar tulang daun dengan lapisan tepung putih keabuan di bawah daun pagi hari.",
                    organicTreatment = "Cabut tanaman terinfeksi dini sebelum spora menyebar; semprot larutan kompos Trichoderma.",
                    chemicalTreatment = "Perlakuan benih dengan fungisida Metalaksil atau Dimetomorf sebelum tanam, serta semprotan Simoksanil.",
                    preventionTips = "Tanam serempak dengan jarak tanam 70x25 cm dan hindari penanaman jagung terus-menerus tanpa jeda.",
                    primaryVisualTrigger = "WHITE_POWDERY"
                ),
                DiseaseEntry(
                    id = "jagung_karat",
                    cropId = "jagung",
                    cropName = "Jagung",
                    diseaseName = "Karat Daun Jagung",
                    scientificName = "Puccinia polysora",
                    pathogenType = PathogenType.JAMUR,
                    symptoms = "Bintik-bintik pustul kecil berwarna jingga kecokelatan seperti karat besi tersebar di kedua sisi permukaan daun.",
                    organicTreatment = "Semprot ekstrak kunyit dan belerang organik mikro pada awal munculnya pustul karat.",
                    chemicalTreatment = "Fungisida berbahan aktif Piraklostrobin atau Propikonazol bila infeksi mencapai daun tongkol.",
                    preventionTips = "Gunakan varietas hibrida toleran karat dan bersihkan sisa jerami jagung setelah panen.",
                    primaryVisualTrigger = "RUST_ORANGE"
                ),
                DiseaseEntry(
                    id = "jagung_hawar",
                    cropId = "jagung",
                    cropName = "Jagung",
                    diseaseName = "Hawar Daun Turcicum",
                    scientificName = "Exserohilum turcicum",
                    pathogenType = PathogenType.JAMUR,
                    symptoms = "Bercak memanjang berbentuk elips seperti cerutu berwarna hijau keabuan lalu cokelat tua pada daun bawah.",
                    organicTreatment = "Aplikasi agen hayati Gliocladium sp. dan pemangkasan daun bawah yang sudah kering.",
                    chemicalTreatment = "Fungisida Mankozeb atau Azoksistrobin apabila bercak meluas sebelum fase pengisian biji.",
                    preventionTips = "Lakukan rotasi dengan kacang-kacangan (kedelai/kacang tanah) dan hindari kepadatan populasi berlebih.",
                    primaryVisualTrigger = "BROWN_NECROTIC"
                )
            )
        ),
        CropCatalogItem(
            id = "kentang",
            name = "Kentang",
            latinName = "Solanum tuberosum",
            category = "Hortikultura Dataran Tinggi",
            optimalTempRange = "15–22 °C",
            optimalHumidityRange = "75–90%",
            summary = "Tanaman dataran tinggi (seperti Alahan Panjang/Solok & Berastagi) yang sangat sensitif terhadap busuk daun saat kabut dingin.",
            diseases = listOf(
                DiseaseEntry(
                    id = "kentang_busuk_daun",
                    cropId = "kentang",
                    cropName = "Kentang",
                    diseaseName = "Busuk Daun Kentang (Late Blight)",
                    scientificName = "Phytophthora infestans",
                    pathogenType = PathogenType.JAMUR,
                    symptoms = "Bercak basah kehijauan tua di tepi daun yang cepat menghitam disertai miselium putih halus di bagian bawah daun.",
                    organicTreatment = "Semprot tembaga organik atau Bacillus amyloliquefaciens secara preventif sebelum kabut sore turun.",
                    chemicalTreatment = "Fungisida sistemik Metalaksil-M + Mankozeb atau Mandipropamid secara bergilir setiap 5 hari saat curah hujan tinggi.",
                    preventionTips = "Lakukan pembumbunan guludan yang tinggi, tanam bibit bersertifikat, dan hindari irigasi curah sore hari.",
                    primaryVisualTrigger = "BROWN_NECROTIC"
                ),
                DiseaseEntry(
                    id = "kentang_bercak_kering",
                    cropId = "kentang",
                    cropName = "Kentang",
                    diseaseName = "Bercak Kering (Early Blight)",
                    scientificName = "Alternaria solani",
                    pathogenType = PathogenType.JAMUR,
                    symptoms = "Bercak cokelat tua bercincin konsentris seperti papan target panahan pada daun tua dengan halo kuning.",
                    organicTreatment = "Perkuat tanaman dengan pupuk kompos matang + semprot ekstrak bawang putih atau Trichoderma.",
                    chemicalTreatment = "Fungisida Klorotalonil atau Azoksistrobin saat gejala muncul di daun tengah.",
                    preventionTips = "Pastikan kecukupan Nitrogen dan Kalium agar tanaman tidak stres menua dini.",
                    primaryVisualTrigger = "YELLOW_CHLOROSIS"
                )
            )
        ),
        CropCatalogItem(
            id = "tomat",
            name = "Tomat",
            latinName = "Solanum lycopersicum",
            category = "Hortikultura",
            optimalTempRange = "18–27 °C",
            optimalHumidityRange = "60–80%",
            summary = "Tanaman buah bernilai tinggi yang rentan terhadap embun tepung, hawar daun, dan layu bakteri.",
            diseases = listOf(
                DiseaseEntry(
                    id = "tomat_embun_tepung",
                    cropId = "tomat",
                    cropName = "Tomat",
                    diseaseName = "Embun Tepung (Powdery Mildew)",
                    scientificName = "Oidium neolycopersici",
                    pathogenType = PathogenType.JAMUR,
                    symptoms = "Lapisan serbuk putih seperti bedak di permukaan atas daun yang kemudian menguning dan mengering.",
                    organicTreatment = "Semprot larutan soda kue (natrium bikarbonat 5 g/L + 2 ml minyak nabati) atau belerang basah organik.",
                    chemicalTreatment = "Fungisida berbahan aktif Miklobutanil, Tebuconazole, atau Sulfur 80 WG.",
                    preventionTips = "Pangkas tunas air agar sirkulasi udara antar daun lancar dan hindari naungan berlebih.",
                    primaryVisualTrigger = "WHITE_POWDERY"
                ),
                DiseaseEntry(
                    id = "tomat_hawar",
                    cropId = "tomat",
                    cropName = "Tomat",
                    diseaseName = "Hawar Daun & Bercak Septoria",
                    scientificName = "Septoria lycopersici",
                    pathogenType = PathogenType.JAMUR,
                    symptoms = "Banyak bercak kecil bundar bertepi gelap dan pusat pucat abu-abu dimulai dari daun paling bawah.",
                    organicTreatment = "Buang daun tua menyentuh tanah dan aplikasikan semprotan kompos hayati Trichoderma.",
                    chemicalTreatment = "Fungisida Mankozeb atau Tembaga Hidroksida setiap 7 hari setelah hujan.",
                    preventionTips = "Pasang ajir/lanjaran setinggi 150 cm, gunakan mulsa jerami atau plastik, dan siram tepat di zona akar.",
                    primaryVisualTrigger = "BROWN_NECROTIC"
                ),
                DiseaseEntry(
                    id = "tomat_layu",
                    cropId = "tomat",
                    cropName = "Tomat",
                    diseaseName = "Layu Bakteri Tomat",
                    scientificName = "Ralstonia solanacearum",
                    pathogenType = PathogenType.BAKTERI,
                    symptoms = "Daun pucuk layu mendadak meski masih berwarna hijau segar; jika batang dipotong muncul lendir bakteri putih.",
                    organicTreatment = "Kocor akar tanaman sehat di sekitarnya dengan Pseudomonas fluorescens dan tambahkan dolomit untuk pH tanah.",
                    chemicalTreatment = "Tidak efektif dengan pestisida semprot; sanitasi lahan dan gunakan bakterisida tanah berbahan tembaga hanya untuk pencegahan.",
                    preventionTips = "Lakukan sambung batang (grafting) dengan batang bawah terung tahan layu dan rotasi lahan non-Solanaceae.",
                    primaryVisualTrigger = "YELLOW_CHLOROSIS"
                )
            )
        ),
        CropCatalogItem(
            id = "pisang",
            name = "Pisang",
            latinName = "Musa paradisiaca",
            category = "Buah Tropis",
            optimalTempRange = "24–32 °C",
            optimalHumidityRange = "70–90%",
            summary = "Komoditas buah tropis unggulan Nusantara yang perlu pengawasan ketat terhadap bercak daun Sigatoka dan layu Fusarium.",
            diseases = listOf(
                DiseaseEntry(
                    id = "pisang_sigatoka",
                    cropId = "pisang",
                    cropName = "Pisang",
                    diseaseName = "Bercak Daun Sigatoka Kuning & Hitam",
                    scientificName = "Pseudocercospora fijiensis",
                    pathogenType = PathogenType.JAMUR,
                    symptoms = "Garis-garis tipis kuning atau cokelat kemerahan sejajar tulang daun yang melebar menjadi bercak hitam kering dengan halo kuning.",
                    organicTreatment = "Pangkas dan bakar daun yang terinfeksi >50% (sanitasi tajuk), semprot minyak mineral hortikultura + Trichoderma.",
                    chemicalTreatment = "Fungisida Propikonazol atau Mankozeb dicampur perekat non-ionik pada daun muda di musim hujan.",
                    preventionTips = "Jaga jarak tanam minimal 3x3 m, bersihkan anakan berlebih (sisakan 2–3 batang per rumpun), dan perbaiki drainase.",
                    primaryVisualTrigger = "BROWN_NECROTIC"
                ),
                DiseaseEntry(
                    id = "pisang_fusarium",
                    cropId = "pisang",
                    cropName = "Pisang",
                    diseaseName = "Layu Fusarium (Penyakit Panama)",
                    scientificName = "Fusarium oxysporum f.sp. cubense",
                    pathogenType = PathogenType.JAMUR,
                    symptoms = "Daun tua menguning dari tepi menuju ibu tulang daun lalu patah menggantung di sekitar batang semu.",
                    organicTreatment = "Isolasi rumpun sakit dengan parit, berikan kompos kaya Trichoderma harzianum dan kapur pertanian (dolomit).",
                    chemicalTreatment = "Belum ada kuratif kimia efektif di lapangan; fokus karantina area dengan disinfeksi alat potong menggunakan pemutih/alkohol.",
                    preventionTips = "Gunakan bibit kultur jaringan bebas penyakit dan hindari membawa tanah dari kebun terinfeksi.",
                    primaryVisualTrigger = "YELLOW_CHLOROSIS"
                ),
                DiseaseEntry(
                    id = "pisang_darah",
                    cropId = "pisang",
                    cropName = "Pisang",
                    diseaseName = "Penyakit Darah Bakteri",
                    scientificName = "Ralstonia syzygii subsp. celebesensis",
                    pathogenType = PathogenType.BAKTERI,
                    symptoms = "Daun menguning kemerahan, jantung pisang menghitam mengering, dan daging buah membusuk cokelat kemerahan.",
                    organicTreatment = "Pembungkusan tandan buah segera setelah jantung mekar dan pemotongan jantung jantan dengan pisau steril.",
                    chemicalTreatment = "Sterilisasi parang/pisau panen antar rumpun dengan larutan desinfektan; musnahkan rumpun bergejala.",
                    preventionTips = "Tutup jantung pisang sebelum serangga penyerbuk pembawa bakteri hinggap, terutama pada pisang kepok.",
                    primaryVisualTrigger = "RUST_ORANGE"
                )
            )
        ),
        CropCatalogItem(
            id = "pepaya",
            name = "Pepaya",
            latinName = "Carica papaya",
            category = "Buah Tropis",
            optimalTempRange = "22–30 °C",
            optimalHumidityRange = "65–85%",
            summary = "Buah tropis populer (seperti Pepaya California) yang rentan terhadap virus bercak cincin (PRSV), antraknosa, dan busuk akar.",
            diseases = listOf(
                DiseaseEntry(
                    id = "pepaya_prsv",
                    cropId = "pepaya",
                    cropName = "Pepaya",
                    diseaseName = "Bercak Cincin Pepaya (PRSV)",
                    scientificName = "Papaya ringspot virus",
                    pathogenType = PathogenType.VIRUS,
                    symptoms = "Daun muda bermosaik hijau tua-kuning, helaian menyempit seperti tali sepatu, dan garis berminyak pada tangkai daun.",
                    organicTreatment = "Semprot minyak nimba atau sabun insektisida nabati untuk menekan kutu daun (aphid) penular virus.",
                    chemicalTreatment = "Tidak ada obat virus; kendalikan kutu daun vektor dengan insektisida selektif dan cabut pohon muda yang parah.",
                    preventionTips = "Tanam tanaman pembatas (jagung) di sekeliling kebun pepaya dan jaga nutrisi Kalium + Seng.",
                    primaryVisualTrigger = "YELLOW_CHLOROSIS"
                ),
                DiseaseEntry(
                    id = "pepaya_embun_tepung",
                    cropId = "pepaya",
                    cropName = "Pepaya",
                    diseaseName = "Embun Tepung & Bercak Daun Pepaya",
                    scientificName = "Oidium caricae / Asperisporium caricae",
                    pathogenType = PathogenType.JAMUR,
                    symptoms = "Lapisan tepung putih di permukaan daun muda atau bintik hitam berkeropeng di sisi bawah daun.",
                    organicTreatment = "Semprot larutan belerang organik atau ekstrak daun pepaya fermentasi + air sabun kalium.",
                    chemicalTreatment = "Fungisida Klorotalonil atau Mankozeb 2 g/L secara merata ke bagian bawah daun.",
                    preventionTips = "Bersihkan daun tua menguning yang menggantung di batang dan hindari penanaman terlalu rapat (< 2.5 m).",
                    primaryVisualTrigger = "WHITE_POWDERY"
                ),
                DiseaseEntry(
                    id = "pepaya_phytophthora",
                    cropId = "pepaya",
                    cropName = "Pepaya",
                    diseaseName = "Busuk Pangkal & Daun Phytophthora",
                    scientificName = "Phytophthora palmivora",
                    pathogenType = PathogenType.JAMUR,
                    symptoms = "Bercak basah kecokelatan di pangkal tangkai daun dan buah muda disertai lapisan kapang putih saat hujan.",
                    organicTreatment = "Tinggikan guludan tanah, tabur Trichoderma di perakaran, dan oles pasta kapur + tembaga di batang.",
                    chemicalTreatment = "Fungisida berbahan aktif Fosetil-Al atau Metalaksil saat musim penghujan lebat.",
                    preventionTips = "Pastikan tidak ada genangan air di sekitar pangkal batang pepaya selama lebih dari 4 jam.",
                    primaryVisualTrigger = "BROWN_NECROTIC"
                )
            )
        ),
        CropCatalogItem(
            id = "hias",
            name = "Tanaman Hias",
            latinName = "Monstera / Anthurium / Anggrek",
            category = "Hortikultura Hias",
            optimalTempRange = "20–28 °C",
            optimalHumidityRange = "55–75%",
            summary = "Koleksi tanaman hias daun dan bunga (Monstera, Aglonema, Anggrek) yang rentan terhadap bercak daun bakteri dan kutu putih.",
            diseases = listOf(
                DiseaseEntry(
                    id = "hias_bercak_bakteri",
                    cropId = "hias",
                    cropName = "Tanaman Hias",
                    diseaseName = "Bercak Daun & Busuk Lunak Bakteri",
                    scientificName = "Xanthomonas / Erwinia sp.",
                    pathogenType = PathogenType.BAKTERI,
                    symptoms = "Bercak berair gelap dengan tepi kuning cerah yang cepat meluas saat daun sering disemprot air (misting) malam hari.",
                    organicTreatment = "Gunting bagian daun sakit dengan gunting steril alkohol 70%, tabur bubuk kayu manis pada luka potongan.",
                    chemicalTreatment = "Bakterisida berbahan aktif Tembaga Oksiklorida dosis rendah (1 g/L) di pagi hari.",
                    preventionTips = "Siram hanya di media tanam pada pagi hari, gunakan media porous (pakis, perlit, sekam bakar).",
                    primaryVisualTrigger = "BROWN_NECROTIC"
                ),
                DiseaseEntry(
                    id = "hias_kutu_putih",
                    cropId = "hias",
                    cropName = "Tanaman Hias",
                    diseaseName = "Serangan Kutu Putih & Embun Jelaga",
                    scientificName = "Pseudococcus sp. / Capnodium sp.",
                    pathogenType = PathogenType.HAMA,
                    symptoms = "Gumpalan kapas putih di ketiak dan balik daun disertai lapisan hitam lengket (embun jelaga) dan daun menguning.",
                    organicTreatment = "Lap daun dengan kapas alkohol 70% atau semprot campuran minyak mimba 5 ml/L + sabun cair lembut.",
                    chemicalTreatment = "Insektisida sistemik ringan berbahan aktif Imidakloprid untuk infestasi berat.",
                    preventionTips = "Karantina tanaman baru selama 14 hari dan pastikan sirkulasi udara ruangan/teras baik.",
                    primaryVisualTrigger = "WHITE_POWDERY"
                )
            )
        )
    )

    fun findNearestCity(lat: Double, lon: Double): IndonesianCity {
        return indonesianCities.minByOrNull { city ->
            val dLat = city.latitude - lat
            val dLon = city.longitude - lon
            dLat * dLat + dLon * dLon
        } ?: defaultCity
    }

    fun searchCitiesOffline(query: String): List<IndonesianCity> {
        val trimmed = query.trim().lowercase()
        if (trimmed.isEmpty()) return indonesianCities
        return indonesianCities.filter {
            it.name.lowercase().contains(trimmed) || it.province.lowercase().contains(trimmed)
        }
    }

    fun getCommodityPricesForLocation(locationName: String): List<CommodityPriceItem> {
        val lower = locationName.lowercase()
        val (regionLabel, multiplier, chiliAdjust, riceAdjust) = when {
            "sumatera" in lower || "padang" in lower || "bukittinggi" in lower || "solok" in lower || "medan" in lower || "riau" in lower || "palembang" in lower || "aceh" in lower || "jambi" in lower || "lampung" in lower ->
                RegionFactor("Sumatera", 1.03, 0.94, 1.04)
            "jawa" in lower || "jakarta" in lower || "bandung" in lower || "semarang" in lower || "yogyakarta" in lower || "surabaya" in lower || "malang" in lower || "garut" in lower || "bogor" in lower ->
                RegionFactor("Jawa", 0.96, 0.97, 0.95)
            "kalimantan" in lower || "pontianak" in lower || "banjarmasin" in lower || "samarinda" in lower ->
                RegionFactor("Kalimantan", 1.11, 1.14, 1.08)
            "sulawesi" in lower || "makassar" in lower || "manado" in lower || "palu" in lower ->
                RegionFactor("Sulawesi", 1.04, 1.05, 0.98)
            "papua" in lower || "maluku" in lower || "jayapura" in lower || "ambon" in lower ->
                RegionFactor("Maluku & Papua", 1.24, 1.28, 1.15)
            else ->
                RegionFactor("Bali & Nusa Tenggara", 1.05, 1.06, 1.02)
        }

        // Deterministic slight city-level micro variation so switching e.g. Padang vs Bukittinggi updates cleanly
        val citySeed = (abs(locationName.hashCode()) % 5) - 2 // -2% .. +2%
        val micro = 1.0 + (citySeed * 0.01)

        fun calcLocal(national: Int, specificFactor: Double): Int {
            val raw = (national * specificFactor * micro).toInt()
            return ((raw + 250) / 500) * 500
        }

        return listOf(
            CommodityPriceItem(
                commodityName = "Cabai Merah Keriting",
                unit = "kg",
                localPriceIdr = calcLocal(48500, chiliAdjust),
                nationalAverageIdr = 48500,
                dailyChangePercent = if (chiliAdjust < 1.0) -1.8 else 2.4,
                regionLabel = regionLabel
            ),
            CommodityPriceItem(
                commodityName = "Beras Medium (Padi)",
                unit = "kg",
                localPriceIdr = calcLocal(14200, riceAdjust),
                nationalAverageIdr = 14200,
                dailyChangePercent = 0.6,
                regionLabel = regionLabel
            ),
            CommodityPriceItem(
                commodityName = "Jagung Pipilan Kering",
                unit = "kg",
                localPriceIdr = calcLocal(6200, multiplier),
                nationalAverageIdr = 6200,
                dailyChangePercent = 1.1,
                regionLabel = regionLabel
            ),
            CommodityPriceItem(
                commodityName = "Kentang Dieng/Solok",
                unit = "kg",
                localPriceIdr = calcLocal(16500, if ("solok" in lower || "padang" in lower || "wonosobo" in lower || "bandung" in lower) 0.90 else multiplier),
                nationalAverageIdr = 16500,
                dailyChangePercent = -0.9,
                regionLabel = regionLabel
            ),
            CommodityPriceItem(
                commodityName = "Tomat Sayur Segar",
                unit = "kg",
                localPriceIdr = calcLocal(11500, if ("bukittinggi" in lower || "garut" in lower || "malang" in lower) 0.88 else multiplier),
                nationalAverageIdr = 11500,
                dailyChangePercent = -2.1,
                regionLabel = regionLabel
            ),
            CommodityPriceItem(
                commodityName = "Pisang Kepok Kuning",
                unit = "sisir",
                localPriceIdr = calcLocal(22000, if ("sumatera" in lower || "padang" in lower || "lampung" in lower) 0.91 else multiplier),
                nationalAverageIdr = 22000,
                dailyChangePercent = 1.5,
                regionLabel = regionLabel
            ),
            CommodityPriceItem(
                commodityName = "Pepaya California",
                unit = "kg",
                localPriceIdr = calcLocal(9500, if ("jawa" in lower || "lampung" in lower) 0.92 else multiplier),
                nationalAverageIdr = 9500,
                dailyChangePercent = 0.4,
                regionLabel = regionLabel
            )
        )
    }

    private data class RegionFactor(
        val label: String,
        val baseMultiplier: Double,
        val chiliMultiplier: Double,
        val riceMultiplier: Double
    )
}
