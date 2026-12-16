package dev.arcast;

/**
 * Self-contained geocentric ephemeris (tropical zodiac, equinox of date).
 * Based on Paul Schlyter's "How to compute planetary positions" with the
 * main perturbation terms for the Moon, Jupiter, Saturn and Uranus.
 * Accuracy is roughly 1-2 arcminutes for the planets, a few arcminutes
 * for the Moon and Pluto (Pluto valid ~1885-2099) — plenty for transit orbs.
 */
public final class Ephemeris {

    // Body indices
    public static final int SUN = 0, MOON = 1, MERCURY = 2, VENUS = 3, MARS = 4,
            JUPITER = 5, SATURN = 6, URANUS = 7, NEPTUNE = 8, PLUTO = 9,
            NODE = 10, ASC = 11, MC = 12, CHIRON = 13,
            /** The South Node (Ketu), always opposite the North Node. Used with Vedic aspects. */
            KETU = 14;
    /** Size of the arrays indexed by body. */
    public static final int BODIES = 15;

    public static final String[] NAMES = {
            "Sun", "Moon", "Mercury", "Venus", "Mars", "Jupiter", "Saturn",
            "Uranus", "Neptune", "Pluto", "North Node", "Ascendant", "Midheaven", "Chiron", "South Node"};

    // ︎ forces text (non-emoji) presentation
    public static final String[] GLYPHS = {
            "☉", "☽", "☿", "♀︎", "♂︎", "♃", "♄",
            "♅", "♆", "♇", "☊", "AC", "MC", "⚷", "☋"};

    // ---------- Nakshatras (sidereal zodiac) ----------

    public static final String[] NAKSHATRAS = {
            "Ashwini", "Bharani", "Krittika", "Rohini", "Mrigashira", "Ardra", "Punarvasu",
            "Pushya", "Ashlesha", "Magha", "Purva Phalguni", "Uttara Phalguni", "Hasta",
            "Chitra", "Swati", "Vishakha", "Anuradha", "Jyeshtha", "Mula", "Purva Ashadha",
            "Uttara Ashadha", "Shravana", "Dhanishta", "Shatabhisha", "Purva Bhadrapada",
            "Uttara Bhadrapada", "Revati"};
    /** Vimshottari lords, repeating every nine nakshatras from Ashwini. */
    private static final String[] NAKSHATRA_LORDS = {
            "Ketu", "Venus", "Sun", "Moon", "Mars", "Rahu", "Jupiter", "Saturn", "Mercury"};

    /** e.g. "Rohini, pada 2 (lord: Moon)" for a sidereal longitude. */
    // ---------- decans ----------

    public static final int DECANS_OFF = 0, DECANS_CHALDEAN = 1, DECANS_TRIPLICITY = 2, DECANS_DREKKANA = 3;
    public static final String[] DECAN_SYSTEMS = {
            "Off", "Chaldean faces (traditional)", "Triplicity (modern rulers)", "Drekkana D3 (Vedic)"};
    /** Chaldean order, slowest to fastest; Aries' first face is Mars, then the order repeats. */
    private static final int[] CHALDEAN = {SATURN, JUPITER, MARS, SUN, VENUS, MERCURY, MOON};
    private static final int[] RULER_MODERN = {MARS, VENUS, MERCURY, MOON, SUN, MERCURY, VENUS, PLUTO,
            JUPITER, SATURN, URANUS, NEPTUNE};
    private static final int[] RULER_TRADITIONAL = {MARS, VENUS, MERCURY, MOON, SUN, MERCURY, VENUS, MARS,
            JUPITER, SATURN, SATURN, JUPITER};

    /** Which decan (1-3) of its sign a longitude falls in. */
    public static int decanNumber(double lon) {
        return (int) Math.floor((rev(lon) % 30) / 10) + 1;
    }

    /**
     * The sign a decan borrows, or -1 for Chaldean faces (which have no sign).
     * Triplicity and drekkana decans are the sign itself, then the 5th and 9th signs from it.
     */
    public static int decanSign(double lon, int system) {
        if (system != DECANS_TRIPLICITY && system != DECANS_DREKKANA) return -1;
        return (signOf(lon) + 4 * (decanNumber(lon) - 1)) % 12;
    }

    /** The planet ruling the decan at this longitude. */
    public static int decanRuler(double lon, int system) {
        if (system == DECANS_CHALDEAN) {
            int face = (int) Math.floor(rev(lon) / 10) % 36;
            return CHALDEAN[(2 + face) % 7];
        }
        int sign = decanSign(lon, system);
        if (sign < 0) return -1;
        return system == DECANS_TRIPLICITY ? RULER_MODERN[sign] : RULER_TRADITIONAL[sign];
    }

    /** e.g. "decan 2 · ♃" (Chaldean) or "decan 2 · ♌ ☉" (triplicity / drekkana); "" when off. */
    public static String decanLabel(double lon, int system) {
        if (system == DECANS_OFF || Double.isNaN(lon)) return "";
        int sign = decanSign(lon, system);
        return "decan " + decanNumber(lon) + " · "
                + (sign >= 0 ? SIGN_GLYPHS[sign] + " " : "") + GLYPHS[decanRuler(lon, system)];
    }

    public static String nakshatra(double siderealLon) {
        double span = 360.0 / 27.0;
        double l = rev(siderealLon);
        int n = (int) (l / span) % 27;
        int pada = (int) ((l - n * span) / (span / 4)) + 1;
        return NAKSHATRAS[n] + ", pada " + Math.min(pada, 4) + " (lord: " + NAKSHATRA_LORDS[n % 9] + ")";
    }

    // Zodiac sign glyphs; \uFE0E asks for text (not emoji) style
    public static final String[] SIGN_GLYPHS = {
            "\u2648\uFE0E", "\u2649\uFE0E", "\u264A\uFE0E", "\u264B\uFE0E", "\u264C\uFE0E", "\u264D\uFE0E",
            "\u264E\uFE0E", "\u264F\uFE0E", "\u2650\uFE0E", "\u2651\uFE0E", "\u2652\uFE0E", "\u2653\uFE0E"};

    public static int signOf(double lon) { return (int) (rev(lon) / 30.0) % 12; }

    public static final String[] SIGNS = {"Ari", "Tau", "Gem", "Can", "Leo", "Vir",
            "Lib", "Sco", "Sag", "Cap", "Aqu", "Pis"};

    private Ephemeris() {}

    private static double rev(double x) { x %= 360.0; return x < 0 ? x + 360.0 : x; }
    private static double sind(double x) { return Math.sin(Math.toRadians(x)); }
    private static double cosd(double x) { return Math.cos(Math.toRadians(x)); }
    private static double atan2d(double y, double x) { return Math.toDegrees(Math.atan2(y, x)); }

    public static double julianDay(long utcMillis) { return utcMillis / 86400000.0 + 2440587.5; }

    /** Schlyter day number: days since 2000 Jan 0.0 UT. */
    private static double dayNumber(double jd) { return jd - 2451543.5; }

    private static double eccentricAnomaly(double M, double e) {
        double Mr = Math.toRadians(M);
        double E = Mr + e * Math.sin(Mr) * (1.0 + e * Math.cos(Mr));
        for (int k = 0; k < 30; k++) {
            double dE = (E - e * Math.sin(E) - Mr) / (1 - e * Math.cos(E));
            E -= dE;
            if (Math.abs(dE) < 1e-12) break;
        }
        return Math.toDegrees(E);
    }

    /** Returns {x, y, z} heliocentric ecliptic (or geocentric for the Moon) and fills lon/lat/r. */
    private static double[] orbit(double N, double i, double w, double a, double e, double M) {
        double E = eccentricAnomaly(rev(M), e);
        double xv = a * (cosd(E) - e);
        double yv = a * Math.sqrt(1 - e * e) * sind(E);
        double v = atan2d(yv, xv);
        double r = Math.sqrt(xv * xv + yv * yv);
        double vw = v + w;
        double xh = r * (cosd(N) * cosd(vw) - sind(N) * sind(vw) * cosd(i));
        double yh = r * (sind(N) * cosd(vw) + cosd(N) * sind(vw) * cosd(i));
        double zh = r * (sind(vw) * sind(i));
        double lon = rev(atan2d(yh, xh));
        double lat = atan2d(zh, Math.sqrt(xh * xh + yh * yh));
        return new double[]{lon, lat, r};
    }

    /** Ecliptic longitudes (degrees, tropical) for Sun..Pluto and mean North Node at a UTC instant. */
    public static double[] positions(long utcMillis) {
        double d = dayNumber(julianDay(utcMillis));
        double[] out = new double[11];

        // ---- Sun ----
        double ws = 282.9404 + 4.70935E-5 * d;
        double es = 0.016709 - 1.151E-9 * d;
        double Ms = rev(356.0470 + 0.9856002585 * d);
        double Es = eccentricAnomaly(Ms, es);
        double xvS = cosd(Es) - es;
        double yvS = Math.sqrt(1 - es * es) * sind(Es);
        double vS = atan2d(yvS, xvS);
        double rS = Math.sqrt(xvS * xvS + yvS * yvS);
        double lonSun = rev(vS + ws);
        out[SUN] = lonSun;
        double xs = rS * cosd(lonSun), ys = rS * sind(lonSun);

        // ---- Moon ----
        double Nm = 125.1228 - 0.0529538083 * d;
        double wm = 318.0634 + 0.1643573223 * d;
        double Mm = rev(115.3654 + 13.0649929509 * d);
        double[] mo = orbit(Nm, 5.1454, wm, 60.2666, 0.054900, Mm);
        double Ls = Ms + ws;
        double Lm = Mm + wm + Nm;
        double D = Lm - Ls;
        double F = Lm - Nm;
        double dl = -1.274 * sind(Mm - 2 * D)
                + 0.658 * sind(2 * D)
                - 0.186 * sind(Ms)
                - 0.059 * sind(2 * Mm - 2 * D)
                - 0.057 * sind(Mm - 2 * D + Ms)
                + 0.053 * sind(Mm + 2 * D)
                + 0.046 * sind(2 * D - Ms)
                + 0.041 * sind(Mm - Ms)
                - 0.035 * sind(D)
                - 0.031 * sind(Mm + Ms)
                - 0.015 * sind(2 * F - 2 * D)
                + 0.011 * sind(Mm - 4 * D);
        out[MOON] = rev(mo[0] + dl);
        out[NODE] = rev(Nm);

        // ---- Planets: elements {N, i, w, a, e, M} ----
        double Mj = rev(19.8950 + 0.0830853001 * d);
        double Msat = rev(316.9670 + 0.0334442282 * d);
        double Mu = rev(142.5905 + 0.011725806 * d);
        double[][] el = {
                /*Mercury*/ {48.3313 + 3.24587E-5 * d, 7.0047 + 5.00E-8 * d, 29.1241 + 1.01444E-5 * d, 0.387098, 0.205635 + 5.59E-10 * d, 168.6562 + 4.0923344368 * d},
                /*Venus*/   {76.6799 + 2.46590E-5 * d, 3.3946 + 2.75E-8 * d, 54.8910 + 1.38374E-5 * d, 0.723330, 0.006773 - 1.302E-9 * d, 48.0052 + 1.6021302244 * d},
                /*Mars*/    {49.5574 + 2.11081E-5 * d, 1.8497 - 1.78E-8 * d, 286.5016 + 2.92961E-5 * d, 1.523688, 0.093405 + 2.516E-9 * d, 18.6021 + 0.5240207766 * d},
                /*Jupiter*/ {100.4542 + 2.76854E-5 * d, 1.3030 - 1.557E-7 * d, 273.8777 + 1.64505E-5 * d, 5.20256, 0.048498 + 4.469E-9 * d, Mj},
                /*Saturn*/  {113.6634 + 2.38980E-5 * d, 2.4886 - 1.081E-7 * d, 339.3939 + 2.97661E-5 * d, 9.55475, 0.055546 - 9.499E-9 * d, Msat},
                /*Uranus*/  {74.0005 + 1.3978E-5 * d, 0.7733 + 1.9E-8 * d, 96.6612 + 3.0565E-5 * d, 19.18171 - 1.55E-8 * d, 0.047318 + 7.45E-9 * d, Mu},
                /*Neptune*/ {131.7806 + 3.0173E-5 * d, 1.7700 - 2.55E-7 * d, 272.8461 - 6.027E-6 * d, 30.05826 + 3.313E-8 * d, 0.008606 + 2.15E-9 * d, 260.2471 + 0.005995147 * d},
        };
        for (int k = 0; k < el.length; k++) {
            double[] h = orbit(el[k][0], el[k][1], el[k][2], el[k][3], el[k][4], el[k][5]);
            double lon = h[0], lat = h[1], r = h[2];
            int body = MERCURY + k;
            if (body == JUPITER) {
                lon += -0.332 * sind(2 * Mj - 5 * Msat - 67.6)
                        - 0.056 * sind(2 * Mj - 2 * Msat + 21)
                        + 0.042 * sind(3 * Mj - 5 * Msat + 21)
                        - 0.036 * sind(Mj - 2 * Msat)
                        + 0.022 * cosd(Mj - Msat)
                        + 0.023 * sind(2 * Mj - 3 * Msat + 52)
                        - 0.016 * sind(Mj - 5 * Msat - 69);
            } else if (body == SATURN) {
                lon += 0.812 * sind(2 * Mj - 5 * Msat - 67.6)
                        - 0.229 * cosd(2 * Mj - 4 * Msat - 2)
                        + 0.119 * sind(Mj - 2 * Msat - 3)
                        + 0.046 * sind(2 * Mj - 6 * Msat - 69)
                        + 0.014 * sind(Mj - 3 * Msat + 32);
                lat += -0.020 * cosd(2 * Mj - 4 * Msat - 2)
                        + 0.018 * sind(2 * Mj - 6 * Msat - 49);
            } else if (body == URANUS) {
                lon += 0.040 * sind(Msat - 2 * Mu + 6)
                        + 0.035 * sind(Msat - 3 * Mu + 33)
                        - 0.015 * sind(Mj - Mu + 20);
            }
            out[body] = geocentric(lon, lat, r, xs, ys);
        }

        // ---- Pluto (heliocentric, J2000 ecliptic) ----
        double S = 50.03 + 0.033459652 * d;
        double P = 238.95 + 0.003968789 * d;
        double pl = 238.9508 + 0.00400703 * d
                - 19.799 * sind(P) + 19.848 * cosd(P)
                + 0.897 * sind(2 * P) - 4.956 * cosd(2 * P)
                + 0.610 * sind(3 * P) + 1.211 * cosd(3 * P)
                - 0.341 * sind(4 * P) - 0.190 * cosd(4 * P)
                + 0.128 * sind(5 * P) - 0.034 * cosd(5 * P)
                - 0.038 * sind(6 * P) + 0.031 * cosd(6 * P)
                + 0.020 * sind(S - P) - 0.010 * cosd(S - P);
        double pb = -3.9082
                - 5.453 * sind(P) - 14.975 * cosd(P)
                + 3.527 * sind(2 * P) + 1.673 * cosd(2 * P)
                - 1.051 * sind(3 * P) + 0.328 * cosd(3 * P)
                + 0.179 * sind(4 * P) - 0.292 * cosd(4 * P)
                + 0.019 * sind(5 * P) + 0.100 * cosd(5 * P)
                - 0.031 * sind(6 * P) - 0.026 * cosd(6 * P)
                + 0.011 * cosd(S - P);
        double pr = 40.72
                + 6.68 * sind(P) + 6.90 * cosd(P)
                - 1.18 * sind(2 * P) - 0.03 * cosd(2 * P)
                + 0.15 * sind(3 * P) - 0.14 * cosd(3 * P);
        // Schlyter's Pluto series already gives longitude for the equinox of date
        out[PLUTO] = geocentric(pl, pb, pr, xs, ys);

        return out;
    }

    private static double geocentric(double lon, double lat, double r, double xs, double ys) {
        double x = r * cosd(lon) * cosd(lat) + xs;
        double y = r * sind(lon) * cosd(lat) + ys;
        return rev(atan2d(y, x));
    }

    /** {ASC, MC} in degrees for a UTC instant and geographic position (east longitude positive). */
    public static double[] angles(long utcMillis, double latitude, double longitudeEast) {
        double jd = julianDay(utcMillis);
        double T = (jd - 2451545.0) / 36525.0;
        double gmst = 280.46061837 + 360.98564736629 * (jd - 2451545.0)
                + 0.000387933 * T * T - T * T * T / 38710000.0;
        double ramc = rev(gmst + longitudeEast);
        double eps = 23.4392911 - 0.0130042 * T;
        double mc = rev(atan2d(sind(ramc), cosd(ramc) * cosd(eps)));
        double asc = rev(atan2d(cosd(ramc),
                -(sind(ramc) * cosd(eps) + Math.tan(Math.toRadians(latitude)) * sind(eps))));
        return new double[]{asc, mc};
    }

    // ---------- Chiron ----------

    /**
     * Chiron's heliocentric ecliptic x/y (AU) as Chebyshev series in 20-year segments from
     * 1900 to 2100, fitted to Swiss Ephemeris (error under ~15″). Turned geocentric with the Sun.
     */
    private static final double CHIRON_JD0 = 2415020.5, CHIRON_SEG = 7305.0;
    private static final double[][][] CHIRON_SERIES = {
            {{10.930872756, 10.654406487, -2.823749403, -0.102745886, 0.070558571, -0.02832048, 0.010154277, -0.00217393, 0.000240942, -4.8885e-05, -4.4403e-05, 1.34e-06, 1.9694e-05, 1.72e-06, -1.68e-06},
             {-6.579432663, 6.626234274, 2.369587965, -0.669912014, 0.105291005, -0.020320027, 0.00093943, 0.001421827, -0.000497925, 0.00017628, -5.5251e-05, -1.3576e-05, -1.1032e-05, 9.167e-06, -1.133e-06}},
            {{10.022692624, -11.148772328, -2.325469259, 0.191664261, 0.071466896, 0.020401412, 0.005443883, 0.002127098, 0.000354028, -0.000108382, 1.54e-05, 3.9123e-05, -1.1842e-05, -1.2296e-05, 4.131e-06},
             {8.859790991, 4.875147936, -2.657269673, -0.570184187, -0.072295679, -0.009609917, -0.001460915, 0.000348731, 0.000611844, 7.7067e-05, -3.7605e-05, 2.5886e-05, 2.6539e-05, -1.4812e-05, -1.088e-06}},
            {{1.180316041, 10.273797126, 4.14221257, -2.193532986, -0.030169848, 0.329745761, -0.10027158, -0.030170467, 0.030822138, -0.004217185, -0.005433681, 0.002940002, 0.000240383, -0.000882628, 0.000322025},
             {-3.584186183, -10.568008011, 5.105781475, 0.845907621, -0.846353093, 0.121828294, 0.107796164, -0.058843575, -0.002232001, 0.013346755, -0.004231187, -0.001602467, 0.001561895, -0.000280309, -0.000318836}},
            {{15.933925741, -0.513695336, -2.800092539, 0.046113847, -0.00610887, 0.001450076, 0.00185192, -0.000266214, -0.000147928, -1.5515e-05, -2.6828e-05, 1.8411e-05, 1.9137e-05, -4.075e-06, -3.66e-07},
             {1.548015845, 10.484618236, -0.250871097, -0.306032348, 0.003580422, -0.008224503, 0.000862448, 0.000493494, -6.7923e-05, -2.644e-05, -2.1284e-05, -3.3898e-05, 1.6358e-05, 5.285e-06, 1.339e-06}},
            {{0.769268702, -9.936660877, 3.709343344, 2.045017274, 0.185350809, -0.19780645, -0.111560508, -0.014310131, 0.014237418, 0.009602312, 0.00167684, -0.001362223, -0.001059081, -0.000241589, 0.000144948},
             {5.372337491, -10.977453524, -4.851744118, 0.525415155, 0.691109858, 0.194519245, -0.028174229, -0.046090521, -0.015622366, 0.001794001, 0.00415857, 0.001649863, -0.000139389, -0.000453474, -0.000212181}},
            {{10.307184787, 11.319250028, -2.813569766, -0.144229944, 0.103570888, -0.036780901, 0.00953579, -0.002928659, 0.000764969, 6.8636e-05, -9.3419e-05, -1.1274e-05, 9.152e-06, 1.1415e-05, -2.857e-06},
             {-6.566699755, 6.078210976, 2.632672048, -0.751143582, 0.12008823, -0.0146086, -8.8307e-05, 0.000897046, -0.000957963, 0.000391621, -1.0726e-05, -1.0879e-05, -2.766e-05, 5.984e-06, 1.0305e-05}},
            {{10.662281076, -10.54313555, -2.341821748, 0.155407062, 0.048772036, 0.019260658, 0.005613662, 0.000571147, 6.5269e-05, 2.8579e-05, 3.764e-06, 3.692e-05, 2.195e-06, -1.0598e-05, -3.092e-06},
             {8.943976082, 5.462083922, -2.435114731, -0.506058702, -0.066384906, -0.012510813, 0.000630025, 0.000808231, 7.7783e-05, 6.087e-06, -2.497e-05, -9.477e-06, 2.3846e-05, 5.96e-07, 2.2e-06}},
            {{0.802090776, 9.107260964, 4.887978652, -2.045536083, -0.278432506, 0.369849142, -0.046615253, -0.059874358, 0.026553048, 0.005870697, -0.007917586, 0.000802437, 0.001706322, -0.000843571, -0.0002147},
             {-2.857671637, -11.601084289, 4.629057939, 1.288185901, -0.852610286, 0.003176622, 0.149089992, -0.040950681, -0.020472848, 0.015009441, 0.000473524, -0.003749661, 0.000954624, 0.000677499, -0.000518604}},
            {{15.894177309, 0.25527663, -2.819883898, 0.055227313, 0.000272683, -1.2042e-05, -0.001093323, -4.872e-05, 0.000362075, 1.7856e-05, -8.2657e-05, -1.2646e-05, 2.9736e-05, 4.425e-06, -7.936e-06},
             {1.060902043, 10.536611089, -0.142963009, -0.313420757, 0.010575808, -0.003483456, 0.000310435, -0.000828203, 1.58e-07, 0.000140013, 1.7362e-05, -4.6762e-05, -3.668e-06, 1.0465e-05, 4.892e-06}},
            {{1.108315885, -10.966419487, 2.90418468, 1.946292381, 0.319377474, -0.098374833, -0.093795153, -0.029417815, 0.002323018, 0.006653938, 0.002977414, 0.000237952, -0.000513359, -0.000336023, -8.2091e-05},
             {6.180155643, -9.842948402, -5.092002478, 0.151533738, 0.548104583, 0.212367445, 0.018504247, -0.026938739, -0.01671753, -0.003362875, 0.001489939, 0.001506038, 0.000491986, -3.38e-05, -0.000128997}}
    };

    private static double cheb(double[] c, double u) {
        double b1 = 0, b2 = 0;
        for (int k = c.length - 1; k >= 1; k--) {
            double t = 2 * u * b1 - b2 + c[k];
            b2 = b1;
            b1 = t;
        }
        return u * b1 - b2 + c[0];
    }

    /** Geocentric ecliptic longitude of Chiron, or NaN outside 1900–2100. */
    public static double chiron(long utcMillis) {
        double jd = julianDay(utcMillis);
        int k = (int) Math.floor((jd - CHIRON_JD0) / CHIRON_SEG);
        if (k < 0 || k >= CHIRON_SERIES.length) return Double.NaN;
        double u = (jd - (CHIRON_JD0 + k * CHIRON_SEG)) / CHIRON_SEG * 2 - 1;
        double x = cheb(CHIRON_SERIES[k][0], u), y = cheb(CHIRON_SERIES[k][1], u);
        // Sun's geocentric position (same model as positions())
        double d = dayNumber(jd);
        double ws = 282.9404 + 4.70935E-5 * d;
        double es = 0.016709 - 1.151E-9 * d;
        double Ms = rev(356.0470 + 0.9856002585 * d);
        double Es = eccentricAnomaly(Ms, es);
        double xv = cosd(Es) - es, yv = Math.sqrt(1 - es * es) * sind(Es);
        double lonSun = rev(atan2d(yv, xv) + ws), rS = Math.sqrt(xv * xv + yv * yv);
        return rev(atan2d(y + rS * sind(lonSun), x + rS * cosd(lonSun)));
    }

    // ---------- True node ----------

    /**
     * True (osculating) lunar node: the mean node plus periodic terms. The first five are from
     * Meeus (Astronomical Algorithms, ch. 47); the rest were fitted to Swiss Ephemeris, which this
     * matches to within ~3′ (typically under 1′) for 1900–2100.
     */
    public static double trueNode(long utcMillis) {
        double T = (julianDay(utcMillis) - 2451545.0) / 36525.0;
        double D = 297.8501921 + 445267.1114034 * T;
        double M = 357.5291092 + 35999.0502909 * T;
        double Mp = 134.9633964 + 477198.8675055 * T;
        double F = 93.2720950 + 483202.0175233 * T;
        double om = 125.0445479 - 1934.1362891 * T + 0.0020754 * T * T;
        return rev(om
                + (0.1178) * sind(2 * F)
                + (0.0411) * sind(Mp - 2 * F)
                + (0.0329) * sind(Mp)
                + (0.0046) * sind(Mp + 2 * F)
                + (-0.081) * sind(2 * Mp - 2 * F)
                + (-0.1502) * sind(M)
                + (-0.0043) * sind(D - Mp)
                + (-0.0614) * sind(2 * D - M - 2 * F)
                + (-0.008) * sind(2 * D - M)
                + (0.015) * sind(2 * D - 2 * Mp)
                + (0.0184) * sind(2 * D - Mp - 2 * F)
                + (0.0488) * sind(2 * D - Mp)
                + (-1.4976) * sind(2 * D - 2 * F)
                + (-0.1227) * sind(2 * D)
                + (-0.015) * sind(2 * D + Mp - 2 * F)
                + (-0.0049) * sind(2 * D + Mp)
                + (0.0324) * sind(2 * D + M - 2 * F)
                + (0.0199) * sind(4 * D - 4 * F));
    }

    // ---------- Sidereal zodiac ----------

    public static final String[] AYANAMSA_NAMES = {
            "Lahiri (Chitrapaksha)", "Fagan-Bradley", "Raman", "Krishnamurti (KP)"};
    /** Ayanamsa at J2000.0 in degrees, as defined by Swiss Ephemeris. */
    private static final double[] AYANAMSA_J2000 = {
            23.857092353708822, 24.740299994434963, 22.4107910403265, 23.760240040326494};

    /** Ayanamsa (tropical − sidereal) in degrees: the J2000 value plus general precession. */
    public static double ayanamsa(int which, long utcMillis) {
        double T = (julianDay(utcMillis) - 2451545.0) / 36525.0;
        return AYANAMSA_J2000[which] + (5028.796195 * T + 1.1054348 * T * T) / 3600.0;
    }

    // ---------- Houses ----------

    public static final int PLACIDUS = 0, KOCH = 1, WHOLE_SIGN = 2, EQUAL = 3, PORPHYRY = 4,
            REGIOMONTANUS = 5, CAMPANUS = 6;
    public static final String[] HOUSE_SYSTEMS = {
            "Placidus", "Koch", "Whole Sign", "Equal", "Porphyry", "Regiomontanus", "Campanus"};

    /** Ascendant for a given sidereal angle (RAMC-like) and pole height. */
    private static double ascFor(double theta, double eps, double pole) {
        return rev(atan2d(cosd(theta),
                -(sind(theta) * cosd(eps) + Math.tan(Math.toRadians(pole)) * sind(eps))));
    }

    /**
     * House cusps 1..12 (index 0 = 1st house) in the given system, shifted by an ayanamsa
     * (0 for the tropical zodiac). Whole Sign and Equal are measured from the Ascendant in the
     * chosen zodiac. Systems that break down near the poles fall back to Porphyry there.
     */
    public static double[] houses(long utcMillis, double latitude, double longitudeEast, int system, double ayanamsa) {
        double jd = julianDay(utcMillis);
        double T = (jd - 2451545.0) / 36525.0;
        double gmst = 280.46061837 + 360.98564736629 * (jd - 2451545.0)
                + 0.000387933 * T * T - T * T * T / 38710000.0;
        double ramc = rev(gmst + longitudeEast);
        double eps = 23.4392911 - 0.0130042 * T;
        double[] am = angles(utcMillis, latitude, longitudeEast);
        double asc = am[0], mc = am[1];
        double[] c = new double[12];

        if (system == WHOLE_SIGN || system == EQUAL) {
            double a = rev(asc - ayanamsa);
            double start = system == WHOLE_SIGN ? Math.floor(a / 30.0) * 30.0 : a;
            for (int i = 0; i < 12; i++) c[i] = rev(start + 30 * i);
            return c;
        }

        double c11 = Double.NaN, c12 = Double.NaN, c2 = Double.NaN, c3 = Double.NaN;
        if (system == PLACIDUS) {
            c11 = placidusCusp(ramc, eps, latitude, 1.0 / 3, false);
            c12 = placidusCusp(ramc, eps, latitude, 2.0 / 3, false);
            c2 = placidusCusp(ramc, eps, latitude, 2.0 / 3, true);
            c3 = placidusCusp(ramc, eps, latitude, 1.0 / 3, true);
        } else if (system == KOCH) {
            double x = Math.tan(Math.toRadians(latitude))
                    * Math.tan(Math.asin(sind(eps) * sind(mc)));
            if (Math.abs(x) <= 1) {
                double ad = Math.toDegrees(Math.asin(x));
                double step = (90 + ad) / 3;
                c11 = ascFor(ramc - ad + step - 90, eps, latitude);
                c12 = ascFor(ramc - ad + 2 * step - 90, eps, latitude);
                c2 = ascFor(ramc - ad + 4 * step - 90, eps, latitude);
                c3 = ascFor(ramc - ad + 5 * step - 90, eps, latitude);
            }
        } else if (system == REGIOMONTANUS || system == CAMPANUS) {
            double[] hs = {30, 60, 120, 150};
            double[] out = new double[4];
            for (int k = 0; k < 4; k++) {
                double h = hs[k];
                double offset, pole;
                if (system == REGIOMONTANUS) {
                    offset = h;
                    pole = Math.toDegrees(Math.atan(Math.tan(Math.toRadians(latitude)) * sind(h)));
                } else {
                    offset = Math.toDegrees(Math.atan(cosd(latitude) * Math.tan(Math.toRadians(h))));
                    if (h > 90) offset += 180;
                    pole = Math.toDegrees(Math.asin(sind(latitude) * sind(h)));
                }
                out[k] = ascFor(ramc + offset - 90, eps, pole);
            }
            c11 = out[0]; c12 = out[1]; c2 = out[2]; c3 = out[3];
        }
        if (Double.isNaN(c11) || Double.isNaN(c12) || Double.isNaN(c2) || Double.isNaN(c3)) {
            // Porphyry: trisect each quadrant along the ecliptic
            double ic = rev(mc + 180);
            double q1 = rev(asc - mc);          // MC -> ASC
            double q2 = rev(ic - asc);          // ASC -> IC
            c11 = rev(mc + q1 / 3); c12 = rev(mc + 2 * q1 / 3);
            c2 = rev(asc + q2 / 3); c3 = rev(asc + 2 * q2 / 3);
        }
        c[0] = asc; c[9] = mc; c[10] = c11; c[11] = c12; c[1] = c2; c[2] = c3;
        c[6] = rev(asc + 180); c[3] = rev(mc + 180);
        c[4] = rev(c11 + 180); c[5] = rev(c12 + 180); c[7] = rev(c2 + 180); c[8] = rev(c3 + 180);
        for (int i = 0; i < 12; i++) c[i] = rev(c[i] - ayanamsa);
        return c;
    }

    /** Tropical Placidus cusps (kept for callers that don't pass a system). */
    public static double[] houses(long utcMillis, double latitude, double longitudeEast) {
        return houses(utcMillis, latitude, longitudeEast, PLACIDUS, 0);
    }

    /**
     * One Placidus intermediate cusp by iteration. Above the horizon (11th/12th) the cusp's RA is
     * RAMC + f·DSA; below it (2nd/3rd) it is RAMC + 180° − f·NSA. Returns NaN if undefined.
     */
    private static double placidusCusp(double ramc, double eps, double lat, double f, boolean below) {
        double lon = rev(ramc + (below ? 180 - f * 90 : f * 90));
        double tanPhi = Math.tan(Math.toRadians(lat));
        for (int i = 0; i < 30; i++) {
            double decl = Math.toDegrees(Math.asin(sind(eps) * sind(lon)));
            double x = tanPhi * Math.tan(Math.toRadians(decl));
            if (Math.abs(x) > 1) return Double.NaN;
            double ad = Math.toDegrees(Math.asin(x));
            double ra = below ? ramc + 180 - f * (90 - ad) : ramc + f * (90 + ad);
            double next = rev(atan2d(sind(ra), cosd(ra) * cosd(eps)));
            double diff = Math.abs(((next - lon) % 360 + 540) % 360 - 180);
            lon = next;
            if (diff < 1e-7) break;
        }
        return lon;
    }

    /** Which house (1..12) a longitude falls in, given cusps from {@link #houses}. */
    public static int houseOf(double lon, double[] cusps) {
        for (int i = 0; i < 12; i++) {
            double start = cusps[i], end = cusps[(i + 1) % 12];
            double span = rev(end - start);
            if (rev(lon - start) < span) return i + 1;
        }
        return 1;
    }

    public static String ordinal(int n) {
        if (n >= 11 && n <= 13) return n + "th";
        switch (n % 10) {
            case 1: return n + "st";
            case 2: return n + "nd";
            case 3: return n + "rd";
            default: return n + "th";
        }
    }

    public static String format(double lon) {
        lon = rev(lon);
        int sign = (int) (lon / 30);
        double inSign = lon - sign * 30;
        int deg = (int) inSign;
        int min = (int) Math.round((inSign - deg) * 60);
        if (min == 60) { min = 0; deg++; }
        return String.format(java.util.Locale.US, "%2d°%02d′ %s", deg, min, SIGNS[sign]);
    }
}
