// Exams, their subjects and topics in study order. CAT comes from the CAT 2027 52-week planner
// (Topic Tracker: section, area, topic, subtopics, plan week).
window.EXAMS = {
 "CAT": {
  "name": "CAT",
  "q": "CAT",
  "channels": [
   "iquanta",
   "rodha",
   "mba pathshala",
   "mba wallah",
   "elites grid",
   "aptitude jab",
   "cracku",
   "gejo",
   "2iim",
   "bodhee",
   "career launcher",
   "ims",
   "unacademy cat",
   "catking",
   "insideiim"
  ],
  "subjects": [
   {
    "id": "QUANT",
    "name": "Quant",
    "topics": [
     {
      "t": "Calculation speed",
      "a": "Foundations",
      "s": "Squares to 30, cubes to 15, fraction↔% table, approximation",
      "w": "1"
     },
     {
      "t": "Percentages",
      "a": "Arithmetic",
      "s": "% change, successive change, base effect, expenditure, population",
      "w": "2–3"
     },
     {
      "t": "Ratio & Proportion",
      "a": "Arithmetic",
      "s": "Componendo-dividendo, variation, partnership",
      "w": "4"
     },
     {
      "t": "Mixtures & Alligations",
      "a": "Arithmetic",
      "s": "Weighted avg, alligation, replacement",
      "w": "5"
     },
     {
      "t": "Averages",
      "a": "Arithmetic",
      "s": "Weighted averages, add/remove/replace items",
      "w": "6"
     },
     {
      "t": "Profit, Loss & Discount",
      "a": "Arithmetic",
      "s": "CP/SP/MP, successive discounts, false weights",
      "w": "7"
     },
     {
      "t": "Simple & Compound Interest",
      "a": "Arithmetic",
      "s": "CI–SI difference, instalments, effective rate",
      "w": "8"
     },
     {
      "t": "Time & Work",
      "a": "Arithmetic",
      "s": "Work units, efficiency, pipes & cisterns, wages",
      "w": "9"
     },
     {
      "t": "Time, Speed & Distance",
      "a": "Arithmetic",
      "s": "Relative speed, trains, boats, races, circular tracks, clocks",
      "w": "10–11"
     },
     {
      "t": "Factors & divisibility",
      "a": "Number System",
      "s": "No./sum/product of factors, HCF/LCM",
      "w": "13"
     },
     {
      "t": "Remainders & cyclicity",
      "a": "Number System",
      "s": "Fermat, Euler, Wilson, unit & last-two digits",
      "w": "14"
     },
     {
      "t": "Bases & factorials",
      "a": "Number System",
      "s": "Base conversion, trailing zeros, highest power in n!",
      "w": "15"
     },
     {
      "t": "Linear & quadratic equations",
      "a": "Algebra",
      "s": "Roots, sum/product, nature of roots",
      "w": "16"
     },
     {
      "t": "Inequalities & modulus",
      "a": "Algebra",
      "s": "Wavy curve, modulus equations & graphs",
      "w": "17"
     },
     {
      "t": "Functions & graphs",
      "a": "Algebra",
      "s": "Domain/range, transformations, f(f(x)), max/min",
      "w": "18"
     },
     {
      "t": "Logarithms, surds & indices",
      "a": "Algebra",
      "s": "Log rules, equations with indices",
      "w": "20"
     },
     {
      "t": "Progressions & series",
      "a": "Algebra",
      "s": "AP, GP, HP, sum of series, AM-GM",
      "w": "21"
     },
     {
      "t": "Lines, angles & triangles",
      "a": "Geometry",
      "s": "Similarity, congruence, centres",
      "w": "22"
     },
     {
      "t": "Triangle areas & polygons",
      "a": "Geometry",
      "s": "Pythagoras, special triangles, quadrilaterals",
      "w": "23"
     },
     {
      "t": "Circles",
      "a": "Geometry",
      "s": "Chords, tangents, cyclic quads, alternate segment",
      "w": "24"
     },
     {
      "t": "Mensuration (2D & 3D)",
      "a": "Geometry",
      "s": "Cube, cylinder, cone, sphere, frustum",
      "w": "25"
     },
     {
      "t": "Coordinate geometry & trigonometry",
      "a": "Geometry",
      "s": "Lines, distance, area; heights & distances",
      "w": "27"
     },
     {
      "t": "Permutations & combinations",
      "a": "Modern Maths",
      "s": "Arrangements, selections, distributions",
      "w": "28"
     },
     {
      "t": "Probability",
      "a": "Modern Maths",
      "s": "Basic, conditional, expected value",
      "w": "29"
     },
     {
      "t": "Set theory & Venn",
      "a": "Modern Maths",
      "s": "2–3 sets, max/min overlaps",
      "w": "30"
     }
    ]
   },
   {
    "id": "VARC",
    "name": "VARC",
    "topics": [
     {
      "t": "Daily reading habit",
      "a": "Reading",
      "s": "25–30 min/day, varied genres",
      "w": "1"
     },
     {
      "t": "Main idea & tone",
      "a": "RC",
      "s": "One-line summary of every passage",
      "w": "2"
     },
     {
      "t": "Inference questions",
      "a": "RC",
      "s": "What the author implies, not states",
      "w": "3"
     },
     {
      "t": "Detail & vocab-in-context",
      "a": "RC",
      "s": "Locate, don't recall",
      "w": "4"
     },
     {
      "t": "Option elimination",
      "a": "RC",
      "s": "Extreme words, out-of-scope, half-right options",
      "w": "4"
     },
     {
      "t": "Long passages & timing",
      "a": "RC",
      "s": "900+ words in 7–8 min",
      "w": "9"
     },
     {
      "t": "Para summary",
      "a": "VA",
      "s": "Core idea vs supporting detail",
      "w": "5"
     },
     {
      "t": "Para jumbles (TITA)",
      "a": "VA",
      "s": "Opening line, linkers, mandatory pairs",
      "w": "6, 16"
     },
     {
      "t": "Odd sentence out",
      "a": "VA",
      "s": "Theme vs tangent",
      "w": "7"
     },
     {
      "t": "Sentence placement / completion",
      "a": "VA",
      "s": "Flow and pronoun references",
      "w": "8"
     }
    ]
   },
   {
    "id": "DILR",
    "name": "DILR",
    "topics": [
     {
      "t": "Tables & bar charts",
      "a": "DI",
      "s": "",
      "w": "2"
     },
     {
      "t": "Pie charts & line graphs",
      "a": "DI",
      "s": "",
      "w": "3"
     },
     {
      "t": "Caselets",
      "a": "DI",
      "s": "",
      "w": "4"
     },
     {
      "t": "Mixed graphs",
      "a": "DI",
      "s": "2–3 charts in one set",
      "w": "13"
     },
     {
      "t": "Radar & scatter charts",
      "a": "DI",
      "s": "",
      "w": "17"
     },
     {
      "t": "Linear arrangements",
      "a": "LR",
      "s": "",
      "w": "5"
     },
     {
      "t": "Circular arrangements",
      "a": "LR",
      "s": "",
      "w": "6"
     },
     {
      "t": "Distribution / grouping",
      "a": "LR",
      "s": "Matrix sets",
      "w": "7"
     },
     {
      "t": "Selection & conditional sets",
      "a": "LR",
      "s": "",
      "w": "8"
     },
     {
      "t": "Venn diagram sets",
      "a": "LR",
      "s": "",
      "w": "9"
     },
     {
      "t": "Games & tournaments",
      "a": "LR",
      "s": "Round robin, knockout",
      "w": "10"
     },
     {
      "t": "Scheduling & calendars",
      "a": "LR",
      "s": "",
      "w": "11"
     },
     {
      "t": "Quant-based reasoning",
      "a": "LR",
      "s": "Max/min type sets",
      "w": "14"
     },
     {
      "t": "Binary logic",
      "a": "LR",
      "s": "Truth-tellers & liars",
      "w": "15"
     },
     {
      "t": "Routes & networks",
      "a": "LR",
      "s": "",
      "w": "16"
     },
     {
      "t": "Ranking & ordering puzzles",
      "a": "LR",
      "s": "",
      "w": "18"
     },
     {
      "t": "Set selection",
      "a": "Skill",
      "s": "Pick best 2 of 4 in 3 min",
      "w": "20"
     },
     {
      "t": "CAT PYQ sets 2017–2026",
      "a": "PYQs",
      "s": "One year per week",
      "w": "21–30"
     }
    ]
   }
  ]
 },
 "JEE": {
  "name": "JEE",
  "q": "JEE",
  "channels": [
   "physics wallah",
   "vedantu",
   "unacademy",
   "mohit tyagi",
   "eduniti",
   "competishun",
   "mathongo",
   "jee wallah",
   "khan academy",
   "3blue1brown"
  ],
  "subjects": [
   {
    "id": "PHY",
    "name": "Physics",
    "topics": [
     {
      "t": "Units & dimensions",
      "a": "Mechanics",
      "s": "",
      "w": ""
     },
     {
      "t": "Kinematics",
      "a": "Mechanics",
      "s": "",
      "w": ""
     },
     {
      "t": "Newton's laws & friction",
      "a": "Mechanics",
      "s": "",
      "w": ""
     },
     {
      "t": "Work, energy & power",
      "a": "Mechanics",
      "s": "",
      "w": ""
     },
     {
      "t": "Centre of mass & momentum",
      "a": "Mechanics",
      "s": "",
      "w": ""
     },
     {
      "t": "Rotational motion",
      "a": "Mechanics",
      "s": "",
      "w": ""
     },
     {
      "t": "Gravitation",
      "a": "Mechanics",
      "s": "",
      "w": ""
     },
     {
      "t": "Simple harmonic motion",
      "a": "Mechanics",
      "s": "",
      "w": ""
     },
     {
      "t": "Fluids",
      "a": "Properties & heat",
      "s": "",
      "w": ""
     },
     {
      "t": "Elasticity & surface tension",
      "a": "Properties & heat",
      "s": "",
      "w": ""
     },
     {
      "t": "Thermodynamics",
      "a": "Properties & heat",
      "s": "",
      "w": ""
     },
     {
      "t": "Kinetic theory of gases",
      "a": "Properties & heat",
      "s": "",
      "w": ""
     },
     {
      "t": "Waves & sound",
      "a": "Waves & optics",
      "s": "",
      "w": ""
     },
     {
      "t": "Ray optics",
      "a": "Waves & optics",
      "s": "",
      "w": ""
     },
     {
      "t": "Wave optics",
      "a": "Waves & optics",
      "s": "",
      "w": ""
     },
     {
      "t": "Electrostatics",
      "a": "Electricity & magnetism",
      "s": "",
      "w": ""
     },
     {
      "t": "Capacitors",
      "a": "Electricity & magnetism",
      "s": "",
      "w": ""
     },
     {
      "t": "Current electricity",
      "a": "Electricity & magnetism",
      "s": "",
      "w": ""
     },
     {
      "t": "Magnetic effects of current",
      "a": "Electricity & magnetism",
      "s": "",
      "w": ""
     },
     {
      "t": "Electromagnetic induction",
      "a": "Electricity & magnetism",
      "s": "",
      "w": ""
     },
     {
      "t": "Alternating current",
      "a": "Electricity & magnetism",
      "s": "",
      "w": ""
     },
     {
      "t": "EM waves",
      "a": "Electricity & magnetism",
      "s": "",
      "w": ""
     },
     {
      "t": "Dual nature & photoelectric effect",
      "a": "Modern physics",
      "s": "",
      "w": ""
     },
     {
      "t": "Atoms & nuclei",
      "a": "Modern physics",
      "s": "",
      "w": ""
     },
     {
      "t": "Semiconductors",
      "a": "Modern physics",
      "s": "",
      "w": ""
     }
    ]
   },
   {
    "id": "CHEM",
    "name": "Chemistry",
    "topics": [
     {
      "t": "Mole concept",
      "a": "Physical",
      "s": "",
      "w": ""
     },
     {
      "t": "Atomic structure",
      "a": "Physical",
      "s": "",
      "w": ""
     },
     {
      "t": "Chemical bonding",
      "a": "Physical",
      "s": "",
      "w": ""
     },
     {
      "t": "States of matter",
      "a": "Physical",
      "s": "",
      "w": ""
     },
     {
      "t": "Thermodynamics",
      "a": "Physical",
      "s": "",
      "w": ""
     },
     {
      "t": "Chemical equilibrium",
      "a": "Physical",
      "s": "",
      "w": ""
     },
     {
      "t": "Ionic equilibrium",
      "a": "Physical",
      "s": "",
      "w": ""
     },
     {
      "t": "Electrochemistry",
      "a": "Physical",
      "s": "",
      "w": ""
     },
     {
      "t": "Chemical kinetics",
      "a": "Physical",
      "s": "",
      "w": ""
     },
     {
      "t": "Solutions",
      "a": "Physical",
      "s": "",
      "w": ""
     },
     {
      "t": "Periodic table",
      "a": "Inorganic",
      "s": "",
      "w": ""
     },
     {
      "t": "s & p block",
      "a": "Inorganic",
      "s": "",
      "w": ""
     },
     {
      "t": "d & f block",
      "a": "Inorganic",
      "s": "",
      "w": ""
     },
     {
      "t": "Coordination compounds",
      "a": "Inorganic",
      "s": "",
      "w": ""
     },
     {
      "t": "IUPAC & isomerism",
      "a": "Organic",
      "s": "",
      "w": ""
     },
     {
      "t": "General organic chemistry",
      "a": "Organic",
      "s": "",
      "w": ""
     },
     {
      "t": "Hydrocarbons",
      "a": "Organic",
      "s": "",
      "w": ""
     },
     {
      "t": "Haloalkanes",
      "a": "Organic",
      "s": "",
      "w": ""
     },
     {
      "t": "Alcohols, phenols & ethers",
      "a": "Organic",
      "s": "",
      "w": ""
     },
     {
      "t": "Aldehydes & ketones",
      "a": "Organic",
      "s": "",
      "w": ""
     },
     {
      "t": "Amines",
      "a": "Organic",
      "s": "",
      "w": ""
     },
     {
      "t": "Biomolecules",
      "a": "Organic",
      "s": "",
      "w": ""
     }
    ]
   },
   {
    "id": "MATH",
    "name": "Maths",
    "topics": [
     {
      "t": "Quadratic equations",
      "a": "Algebra",
      "s": "",
      "w": ""
     },
     {
      "t": "Complex numbers",
      "a": "Algebra",
      "s": "",
      "w": ""
     },
     {
      "t": "Sequences & series",
      "a": "Algebra",
      "s": "",
      "w": ""
     },
     {
      "t": "Permutations & combinations",
      "a": "Algebra",
      "s": "",
      "w": ""
     },
     {
      "t": "Binomial theorem",
      "a": "Algebra",
      "s": "",
      "w": ""
     },
     {
      "t": "Matrices & determinants",
      "a": "Algebra",
      "s": "",
      "w": ""
     },
     {
      "t": "Probability",
      "a": "Algebra",
      "s": "",
      "w": ""
     },
     {
      "t": "Functions",
      "a": "Calculus",
      "s": "",
      "w": ""
     },
     {
      "t": "Limits & continuity",
      "a": "Calculus",
      "s": "",
      "w": ""
     },
     {
      "t": "Differentiation",
      "a": "Calculus",
      "s": "",
      "w": ""
     },
     {
      "t": "Application of derivatives",
      "a": "Calculus",
      "s": "",
      "w": ""
     },
     {
      "t": "Integration",
      "a": "Calculus",
      "s": "",
      "w": ""
     },
     {
      "t": "Definite integrals & area",
      "a": "Calculus",
      "s": "",
      "w": ""
     },
     {
      "t": "Differential equations",
      "a": "Calculus",
      "s": "",
      "w": ""
     },
     {
      "t": "Straight lines",
      "a": "Geometry",
      "s": "",
      "w": ""
     },
     {
      "t": "Circles",
      "a": "Geometry",
      "s": "",
      "w": ""
     },
     {
      "t": "Conic sections",
      "a": "Geometry",
      "s": "",
      "w": ""
     },
     {
      "t": "Vectors",
      "a": "Geometry",
      "s": "",
      "w": ""
     },
     {
      "t": "3D geometry",
      "a": "Geometry",
      "s": "",
      "w": ""
     },
     {
      "t": "Trigonometry",
      "a": "Geometry",
      "s": "",
      "w": ""
     }
    ]
   }
  ]
 },
 "NEET": {
  "name": "NEET",
  "q": "NEET",
  "channels": [
   "physics wallah",
   "competition wallah",
   "vedantu",
   "unacademy neet",
   "aakash",
   "khan academy",
   "amoeba sisters",
   "biology by",
   "neet wallah"
  ],
  "subjects": [
   {
    "id": "BIO",
    "name": "Biology",
    "topics": [
     {
      "t": "Cell structure",
      "a": "Cell & diversity",
      "s": "",
      "w": ""
     },
     {
      "t": "Cell cycle & division",
      "a": "Cell & diversity",
      "s": "",
      "w": ""
     },
     {
      "t": "Biomolecules",
      "a": "Cell & diversity",
      "s": "",
      "w": ""
     },
     {
      "t": "Plant kingdom",
      "a": "Cell & diversity",
      "s": "",
      "w": ""
     },
     {
      "t": "Animal kingdom",
      "a": "Cell & diversity",
      "s": "",
      "w": ""
     },
     {
      "t": "Photosynthesis",
      "a": "Plant physiology",
      "s": "",
      "w": ""
     },
     {
      "t": "Respiration in plants",
      "a": "Plant physiology",
      "s": "",
      "w": ""
     },
     {
      "t": "Plant growth",
      "a": "Plant physiology",
      "s": "",
      "w": ""
     },
     {
      "t": "Digestion",
      "a": "Human physiology",
      "s": "",
      "w": ""
     },
     {
      "t": "Breathing",
      "a": "Human physiology",
      "s": "",
      "w": ""
     },
     {
      "t": "Circulation",
      "a": "Human physiology",
      "s": "",
      "w": ""
     },
     {
      "t": "Excretion",
      "a": "Human physiology",
      "s": "",
      "w": ""
     },
     {
      "t": "Locomotion",
      "a": "Human physiology",
      "s": "",
      "w": ""
     },
     {
      "t": "Neural control",
      "a": "Human physiology",
      "s": "",
      "w": ""
     },
     {
      "t": "Hormones",
      "a": "Human physiology",
      "s": "",
      "w": ""
     },
     {
      "t": "Inheritance",
      "a": "Genetics & evolution",
      "s": "",
      "w": ""
     },
     {
      "t": "Molecular basis of inheritance",
      "a": "Genetics & evolution",
      "s": "",
      "w": ""
     },
     {
      "t": "Evolution",
      "a": "Genetics & evolution",
      "s": "",
      "w": ""
     },
     {
      "t": "Human reproduction",
      "a": "Reproduction & ecology",
      "s": "",
      "w": ""
     },
     {
      "t": "Reproductive health",
      "a": "Reproduction & ecology",
      "s": "",
      "w": ""
     },
     {
      "t": "Ecosystem",
      "a": "Reproduction & ecology",
      "s": "",
      "w": ""
     },
     {
      "t": "Biodiversity",
      "a": "Reproduction & ecology",
      "s": "",
      "w": ""
     },
     {
      "t": "Biotechnology",
      "a": "Reproduction & ecology",
      "s": "",
      "w": ""
     }
    ]
   },
   {
    "id": "PHY",
    "name": "Physics",
    "topics": [
     {
      "t": "Kinematics",
      "a": "Mechanics",
      "s": "",
      "w": ""
     },
     {
      "t": "Laws of motion",
      "a": "Mechanics",
      "s": "",
      "w": ""
     },
     {
      "t": "Work, energy & power",
      "a": "Mechanics",
      "s": "",
      "w": ""
     },
     {
      "t": "Rotational motion",
      "a": "Mechanics",
      "s": "",
      "w": ""
     },
     {
      "t": "Gravitation",
      "a": "Mechanics",
      "s": "",
      "w": ""
     },
     {
      "t": "Thermodynamics",
      "a": "Heat & waves",
      "s": "",
      "w": ""
     },
     {
      "t": "Oscillations",
      "a": "Heat & waves",
      "s": "",
      "w": ""
     },
     {
      "t": "Waves",
      "a": "Heat & waves",
      "s": "",
      "w": ""
     },
     {
      "t": "Electrostatics",
      "a": "Electricity",
      "s": "",
      "w": ""
     },
     {
      "t": "Current electricity",
      "a": "Electricity",
      "s": "",
      "w": ""
     },
     {
      "t": "Magnetism",
      "a": "Electricity",
      "s": "",
      "w": ""
     },
     {
      "t": "EMI & AC",
      "a": "Electricity",
      "s": "",
      "w": ""
     },
     {
      "t": "Ray optics",
      "a": "Optics & modern",
      "s": "",
      "w": ""
     },
     {
      "t": "Wave optics",
      "a": "Optics & modern",
      "s": "",
      "w": ""
     },
     {
      "t": "Dual nature",
      "a": "Optics & modern",
      "s": "",
      "w": ""
     },
     {
      "t": "Atoms & nuclei",
      "a": "Optics & modern",
      "s": "",
      "w": ""
     },
     {
      "t": "Semiconductors",
      "a": "Optics & modern",
      "s": "",
      "w": ""
     }
    ]
   },
   {
    "id": "CHEM",
    "name": "Chemistry",
    "topics": [
     {
      "t": "Mole concept",
      "a": "Physical",
      "s": "",
      "w": ""
     },
     {
      "t": "Atomic structure",
      "a": "Physical",
      "s": "",
      "w": ""
     },
     {
      "t": "Chemical bonding",
      "a": "Physical",
      "s": "",
      "w": ""
     },
     {
      "t": "Thermodynamics",
      "a": "Physical",
      "s": "",
      "w": ""
     },
     {
      "t": "Equilibrium",
      "a": "Physical",
      "s": "",
      "w": ""
     },
     {
      "t": "Electrochemistry",
      "a": "Physical",
      "s": "",
      "w": ""
     },
     {
      "t": "Chemical kinetics",
      "a": "Physical",
      "s": "",
      "w": ""
     },
     {
      "t": "Periodic table",
      "a": "Inorganic",
      "s": "",
      "w": ""
     },
     {
      "t": "p block",
      "a": "Inorganic",
      "s": "",
      "w": ""
     },
     {
      "t": "d & f block",
      "a": "Inorganic",
      "s": "",
      "w": ""
     },
     {
      "t": "Coordination compounds",
      "a": "Inorganic",
      "s": "",
      "w": ""
     },
     {
      "t": "General organic chemistry",
      "a": "Organic",
      "s": "",
      "w": ""
     },
     {
      "t": "Hydrocarbons",
      "a": "Organic",
      "s": "",
      "w": ""
     },
     {
      "t": "Alcohols & phenols",
      "a": "Organic",
      "s": "",
      "w": ""
     },
     {
      "t": "Aldehydes & ketones",
      "a": "Organic",
      "s": "",
      "w": ""
     },
     {
      "t": "Amines",
      "a": "Organic",
      "s": "",
      "w": ""
     },
     {
      "t": "Biomolecules",
      "a": "Organic",
      "s": "",
      "w": ""
     }
    ]
   }
  ]
 },
 "GATE": {
  "name": "GATE",
  "q": "GATE",
  "channels": [
   "gate smashers",
   "gate wallah",
   "made easy",
   "neso academy",
   "knowledge gate",
   "unacademy gate",
   "ravindrababu ravula",
   "abdul bari",
   "ace academy"
  ],
  "subjects": [
   {
    "id": "APT",
    "name": "Aptitude",
    "topics": [
     {
      "t": "Percentages & ratios",
      "a": "Quantitative",
      "s": "",
      "w": ""
     },
     {
      "t": "Time & work",
      "a": "Quantitative",
      "s": "",
      "w": ""
     },
     {
      "t": "Speed & distance",
      "a": "Quantitative",
      "s": "",
      "w": ""
     },
     {
      "t": "Permutations & probability",
      "a": "Quantitative",
      "s": "",
      "w": ""
     },
     {
      "t": "Data interpretation",
      "a": "Quantitative",
      "s": "",
      "w": ""
     },
     {
      "t": "Grammar & vocabulary",
      "a": "Verbal & reasoning",
      "s": "",
      "w": ""
     },
     {
      "t": "Reading comprehension",
      "a": "Verbal & reasoning",
      "s": "",
      "w": ""
     },
     {
      "t": "Logical reasoning",
      "a": "Verbal & reasoning",
      "s": "",
      "w": ""
     },
     {
      "t": "Spatial reasoning",
      "a": "Verbal & reasoning",
      "s": "",
      "w": ""
     }
    ]
   },
   {
    "id": "MATH",
    "name": "Engineering Maths",
    "topics": [
     {
      "t": "Linear algebra",
      "a": "Maths",
      "s": "",
      "w": ""
     },
     {
      "t": "Calculus",
      "a": "Maths",
      "s": "",
      "w": ""
     },
     {
      "t": "Probability & statistics",
      "a": "Maths",
      "s": "",
      "w": ""
     },
     {
      "t": "Discrete mathematics",
      "a": "Maths",
      "s": "",
      "w": ""
     },
     {
      "t": "Graph theory",
      "a": "Maths",
      "s": "",
      "w": ""
     },
     {
      "t": "Differential equations",
      "a": "Maths",
      "s": "",
      "w": ""
     },
     {
      "t": "Numerical methods",
      "a": "Maths",
      "s": "",
      "w": ""
     }
    ]
   },
   {
    "id": "CS",
    "name": "CS core",
    "topics": [
     {
      "t": "Digital logic",
      "a": "Core",
      "s": "",
      "w": ""
     },
     {
      "t": "Computer organisation",
      "a": "Core",
      "s": "",
      "w": ""
     },
     {
      "t": "Programming & data structures",
      "a": "Core",
      "s": "",
      "w": ""
     },
     {
      "t": "Algorithms",
      "a": "Core",
      "s": "",
      "w": ""
     },
     {
      "t": "Theory of computation",
      "a": "Core",
      "s": "",
      "w": ""
     },
     {
      "t": "Compiler design",
      "a": "Core",
      "s": "",
      "w": ""
     },
     {
      "t": "Operating systems",
      "a": "Core",
      "s": "",
      "w": ""
     },
     {
      "t": "Databases",
      "a": "Core",
      "s": "",
      "w": ""
     },
     {
      "t": "Computer networks",
      "a": "Core",
      "s": "",
      "w": ""
     }
    ]
   }
  ]
 },
 "UPSC": {
  "name": "UPSC",
  "q": "UPSC",
  "channels": [
   "studyiq",
   "drishti ias",
   "vision ias",
   "unacademy upsc",
   "only ias",
   "sleepy classes",
   "edukemy",
   "next ias",
   "vajiram"
  ],
  "subjects": [
   {
    "id": "HIS",
    "name": "History",
    "topics": [
     {
      "t": "Indus valley civilisation",
      "a": "History",
      "s": "",
      "w": ""
     },
     {
      "t": "Vedic age",
      "a": "History",
      "s": "",
      "w": ""
     },
     {
      "t": "Mauryas & Guptas",
      "a": "History",
      "s": "",
      "w": ""
     },
     {
      "t": "Medieval India",
      "a": "History",
      "s": "",
      "w": ""
     },
     {
      "t": "Mughal empire",
      "a": "History",
      "s": "",
      "w": ""
     },
     {
      "t": "British conquest",
      "a": "History",
      "s": "",
      "w": ""
     },
     {
      "t": "Revolt of 1857",
      "a": "History",
      "s": "",
      "w": ""
     },
     {
      "t": "National movement",
      "a": "History",
      "s": "",
      "w": ""
     },
     {
      "t": "Gandhian era",
      "a": "History",
      "s": "",
      "w": ""
     },
     {
      "t": "Art & culture",
      "a": "History",
      "s": "",
      "w": ""
     }
    ]
   },
   {
    "id": "POL",
    "name": "Polity",
    "topics": [
     {
      "t": "Making of the Constitution",
      "a": "Polity",
      "s": "",
      "w": ""
     },
     {
      "t": "Preamble",
      "a": "Polity",
      "s": "",
      "w": ""
     },
     {
      "t": "Fundamental rights",
      "a": "Polity",
      "s": "",
      "w": ""
     },
     {
      "t": "DPSP & duties",
      "a": "Polity",
      "s": "",
      "w": ""
     },
     {
      "t": "Parliament",
      "a": "Polity",
      "s": "",
      "w": ""
     },
     {
      "t": "President & PM",
      "a": "Polity",
      "s": "",
      "w": ""
     },
     {
      "t": "Judiciary",
      "a": "Polity",
      "s": "",
      "w": ""
     },
     {
      "t": "Federalism",
      "a": "Polity",
      "s": "",
      "w": ""
     },
     {
      "t": "Local government",
      "a": "Polity",
      "s": "",
      "w": ""
     },
     {
      "t": "Constitutional bodies",
      "a": "Polity",
      "s": "",
      "w": ""
     }
    ]
   },
   {
    "id": "GEO",
    "name": "Geography",
    "topics": [
     {
      "t": "Earth's interior",
      "a": "Geography",
      "s": "",
      "w": ""
     },
     {
      "t": "Plate tectonics",
      "a": "Geography",
      "s": "",
      "w": ""
     },
     {
      "t": "Climatology",
      "a": "Geography",
      "s": "",
      "w": ""
     },
     {
      "t": "Oceanography",
      "a": "Geography",
      "s": "",
      "w": ""
     },
     {
      "t": "Indian monsoon",
      "a": "Geography",
      "s": "",
      "w": ""
     },
     {
      "t": "Indian rivers",
      "a": "Geography",
      "s": "",
      "w": ""
     },
     {
      "t": "Soils & agriculture",
      "a": "Geography",
      "s": "",
      "w": ""
     },
     {
      "t": "World geography",
      "a": "Geography",
      "s": "",
      "w": ""
     }
    ]
   },
   {
    "id": "ECO",
    "name": "Economy",
    "topics": [
     {
      "t": "National income",
      "a": "Economy",
      "s": "",
      "w": ""
     },
     {
      "t": "Inflation",
      "a": "Economy",
      "s": "",
      "w": ""
     },
     {
      "t": "Money & banking",
      "a": "Economy",
      "s": "",
      "w": ""
     },
     {
      "t": "Monetary policy",
      "a": "Economy",
      "s": "",
      "w": ""
     },
     {
      "t": "Budget & fiscal policy",
      "a": "Economy",
      "s": "",
      "w": ""
     },
     {
      "t": "External sector",
      "a": "Economy",
      "s": "",
      "w": ""
     },
     {
      "t": "Agriculture economy",
      "a": "Economy",
      "s": "",
      "w": ""
     },
     {
      "t": "Infrastructure",
      "a": "Economy",
      "s": "",
      "w": ""
     }
    ]
   },
   {
    "id": "ENV",
    "name": "Environment & S&T",
    "topics": [
     {
      "t": "Ecology basics",
      "a": "Environment",
      "s": "",
      "w": ""
     },
     {
      "t": "Biodiversity",
      "a": "Environment",
      "s": "",
      "w": ""
     },
     {
      "t": "Climate change",
      "a": "Environment",
      "s": "",
      "w": ""
     },
     {
      "t": "Pollution",
      "a": "Environment",
      "s": "",
      "w": ""
     },
     {
      "t": "Environment conventions",
      "a": "Environment",
      "s": "",
      "w": ""
     },
     {
      "t": "Space technology",
      "a": "Science & tech",
      "s": "",
      "w": ""
     },
     {
      "t": "Biotechnology",
      "a": "Science & tech",
      "s": "",
      "w": ""
     },
     {
      "t": "Defence technology",
      "a": "Science & tech",
      "s": "",
      "w": ""
     },
     {
      "t": "IT & AI",
      "a": "Science & tech",
      "s": "",
      "w": ""
     }
    ]
   }
  ]
 }
};
window.EXAM_ORDER = ["CAT", "JEE", "NEET", "GATE", "UPSC"];
