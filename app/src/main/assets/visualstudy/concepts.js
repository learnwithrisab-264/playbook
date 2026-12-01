// Maps a pasted JEE-style question (Maths, Physics, Chemistry) to the concept behind it.
// First the subject is guessed from its vocabulary, then that subject's rules are checked.
// Each rule: name (shown to the student), hint (the key visual idea), test (regex on the
// normalised question), query (what to search for a VISUAL explainer of that concept).
// Rules are checked in order, so put specific patterns before general ones.
(function () {
  const MATHS = [
    // ---------- Complex numbers ----------
    { name: "Locus: |z − a| = |z − b|", hint: "z is equally far from a and b, so it lies on the perpendicular bisector of the segment joining them.",
      test: /\|z[-+][^|]*\|=\|z[-+][^|]*\|/, query: "complex numbers locus perpendicular bisector |z-a|=|z-b| geometric interpretation" },
    { name: "Locus: |z − a| + |z − b| = k (ellipse)", hint: "The sum of distances from two fixed points is constant: that's an ellipse with foci a and b.",
      test: /\|z[-+][^|]*\|\+\|z[-+][^|]*\|=/, query: "complex numbers locus ellipse sum of distances foci visualized" },
    { name: "Locus: |z − a| − |z − b| = k (hyperbola)", hint: "The difference of distances from two fixed points is constant: that's a hyperbola branch.",
      test: /\|z[-+][^|]*\|-\|z[-+][^|]*\|=/, query: "complex numbers locus hyperbola difference of distances visualized" },
    { name: "Locus: |z − a| = k·|z − b| (Apollonius circle)", hint: "A constant ratio of distances (k ≠ 1) traces a circle: the circle of Apollonius.",
      test: /\|z[-+][^|]*\|=\d+\|z[-+]/, query: "apollonius circle complex numbers locus visualized" },
    { name: "Locus: |z − a| = r (circle)", hint: "All points at a fixed distance r from a: a circle centred at a.",
      test: /\|z[-+]?[^|]*\|(=|<|>|≤|≥)\d/, query: "complex numbers locus circle |z-a|=r geometric interpretation argand plane" },
    { name: "Argument & locus of arg(z)", hint: "arg((z−a)/(z−b)) = θ means the segment ab subtends a fixed angle at z, so z moves on an arc of a circle.",
      test: /\barg\b|amp\(/, query: "argument of complex number locus arc of circle visualized jee" },
    { name: "Rotation of complex numbers", hint: "Multiplying by e^{iθ} rotates a point about the origin by θ, which turns geometry into algebra.",
      test: /rotat|e\^\(?i|iota|equilateral|square.*vertices|vertices.*square/, query: "rotation of complex numbers geometry visualized jee" },
    { name: "Cube roots of unity (ω)", hint: "1, ω, ω² sit at 120° apart on the unit circle and sum to zero.",
      test: /omega|ω|cube roots? of unity|1\+w\+w/, query: "cube roots of unity omega visualized unit circle" },
    { name: "nth roots of unity / De Moivre", hint: "The nth roots of unity form a regular n-gon on the unit circle.",
      test: /roots? of unity|de ?moivre|cis/, query: "roots of unity de moivre theorem visualized" },
    { name: "Complex numbers: geometry on the Argand plane", hint: "Every complex number is a point/vector: addition is vector addition, multiplication is rotate-and-scale.",
      test: /complex|\bz\b.*\bi\b|\biota\b|conjugate|z̄|zbar|argand/, query: "complex numbers geometric interpretation argand plane animation" },

    // ---------- Calculus ----------
    { name: "Area between curves", hint: "Area = ∫ (top curve − bottom curve) dx between the intersection points.",
      test: /area (bounded|enclosed|between|under|of the region)|region bounded/, query: "area between two curves integration visualized" },
    { name: "Definite integral properties (King's rule)", hint: "∫ₐᵇ f(x)dx = ∫ₐᵇ f(a+b−x)dx: reflecting the interval doesn't change the area.",
      test: /\∫_?0\^|from 0 to|dx.*π|integral.*0.*π\/2|limits? 0 to/, query: "definite integral properties king rule visual proof" },
    { name: "Integration by parts", hint: "∫u dv = uv − ∫v du is the product rule read backwards, and it's an area rearrangement.",
      test: /by parts|∫.*x.*(e\^|sin|cos|log|ln)|x\s*e\^x/, query: "integration by parts visualized geometric" },
    { name: "Limits", hint: "A limit is the value the function approaches as x gets close, not necessarily the value at x.",
      test: /\blim\b|limit|x\s*(→|->|tends to)/, query: "limits calculus visualized intuition" },
    { name: "Continuity & differentiability", hint: "Continuous means no jumps; differentiable means no sharp corners either.",
      test: /continu|differentiab|non-?derivable|left hand derivative/, query: "continuity and differentiability visualized graph" },
    { name: "Maxima & minima", hint: "At a max/min the tangent is flat (f′ = 0); the second derivative tells which one.",
      test: /maxim|minim|greatest value|least value|local (max|min)|extrem/, query: "maxima and minima derivatives visualized" },
    { name: "Tangents & normals", hint: "The tangent's slope is f′(x₀); the normal is perpendicular to it.",
      test: /tangent|normal to the curve/, query: "tangent and normal to a curve derivative visualized" },
    { name: "Monotonicity", hint: "f′ > 0 means the graph climbs; f′ < 0 means it falls.",
      test: /increasing|decreasing|monoton/, query: "increasing decreasing functions derivative visualized" },
    { name: "Differential equations", hint: "A differential equation is a slope field; a solution is a curve that follows the arrows.",
      test: /differential equation|dy\/dx\s*=|d\^?2y|order and degree/, query: "differential equations slope field visualized" },
    { name: "Derivatives", hint: "The derivative is the slope of the tangent: how fast f changes at that instant.",
      test: /deriv|dy\/dx|f'\(|differentiat/, query: "derivative calculus visualized essence" },
    { name: "Integration", hint: "Integration adds up infinitely many thin slices: area under the curve.",
      test: /integra|∫|antideriv/, query: "integration calculus visualized area under curve" },

    // ---------- Algebra ----------
    { name: "Quadratic equations & roots", hint: "The roots are where the parabola meets the x-axis; the discriminant says how many times it does.",
      test: /quadratic|ax\^?2|x\^2.*=\s*0|discriminant|roots? (of|are) .*equation|α.*β|alpha.*beta/, query: "quadratic equation roots parabola graph visualized discriminant" },
    { name: "Sequences & series (AP / GP)", hint: "An AP grows by adding a fixed step; a GP by multiplying by a fixed ratio.",
      test: /\bap\b|\bgp\b|\bhp\b|arithmetic progression|geometric progression|sum of (the )?(first )?n terms|series|sequence/, query: "arithmetic geometric progression series visualized" },
    { name: "Binomial theorem", hint: "Expanding (a+b)ⁿ counts paths: the coefficients are Pascal's triangle.",
      test: /binomial|\(1\s*\+\s*x\)\^|coefficient of x|middle term|general term/, query: "binomial theorem visualized pascal triangle" },
    { name: "Permutations & combinations", hint: "Order matters → permutations; order doesn't → combinations.",
      test: /permut|combinat|arrange|ways|selected|committee|\bncr\b|\bnpr\b/, query: "permutations and combinations visualized intuition" },
    { name: "Probability (conditional / Bayes)", hint: "Conditional probability shrinks the sample space to what you already know.",
      test: /bayes|conditional prob|given that|p\(a\|b\)|p\(.*\|.*\)/, query: "bayes theorem conditional probability visualized" },
    { name: "Probability", hint: "Probability = favourable outcomes / total outcomes, best pictured as areas.",
      test: /probab|dice|coin|cards?|random(ly)?/, query: "probability visualized intuition" },
    { name: "Matrices & determinants", hint: "A matrix is a transformation of space; its determinant is how much it scales area/volume.",
      test: /matri|determinant|\|a\||adj|inverse of a|singular|eigen/, query: "matrices determinant linear transformation visualized" },
    { name: "Functions: domain, range, inverse", hint: "Graph it: the domain is the x-shadow, the range is the y-shadow.",
      test: /domain|range|inverse function|one-?one|onto|bijective|periodic|f\(f\(x\)\)|composite/, query: "functions domain range inverse graph visualized" },
    { name: "Logarithms", hint: "logₐx asks: what power of a gives x?",
      test: /\blog|ln\s*x/, query: "logarithms visualized intuition" },

    // ---------- Vectors & 3D ----------
    { name: "Scalar triple product", hint: "[a b c] is the volume of the parallelepiped built on a, b, c.",
      test: /triple product|\[a b c\]|coplanar|volume of (the )?parallelepiped/, query: "scalar triple product volume parallelepiped visualized" },
    { name: "Cross product", hint: "a × b is perpendicular to both, with length = area of the parallelogram.",
      test: /cross product|a\s*×\s*b|vector product|area of (the )?parallelogram/, query: "cross product visualized 3d" },
    { name: "Dot product & projection", hint: "a·b measures how much a points along b: projection × length.",
      test: /dot product|scalar product|projection|angle between (the )?vectors/, query: "dot product projection visualized" },
    { name: "3D lines & planes", hint: "A plane is fixed by a point and a normal; a line by a point and a direction.",
      test: /plane|skew lines|shortest distance between|direction ratios|direction cosines/, query: "3d geometry lines and planes visualized" },
    { name: "Vectors", hint: "Vectors are arrows: add them tip-to-tail.",
      test: /vector|\bi\s*\+\s*\bj|î|ĵ|k̂/, query: "vectors visualized basics geometry" },

    // ---------- Coordinate geometry ----------
    { name: "Parabola", hint: "Every point is equally far from the focus and the directrix.",
      test: /parabola|y\^?2\s*=\s*\d*\s*a?x|focus.*directrix|latus rectum/, query: "parabola focus directrix visualized" },
    { name: "Ellipse", hint: "The sum of distances to the two foci is constant.",
      test: /ellipse|x\^2\/a\^2\s*\+/, query: "ellipse foci visualized conic section" },
    { name: "Hyperbola", hint: "The difference of distances to the two foci is constant.",
      test: /hyperbola|x\^2\/a\^2\s*-|asymptote/, query: "hyperbola foci asymptotes visualized" },
    { name: "Circles", hint: "All points at fixed distance r from the centre.",
      test: /circle|x\^2\s*\+\s*y\^2|radius|chord/, query: "circle coordinate geometry visualized chord tangent" },
    { name: "Straight lines", hint: "Slope = rise/run; two lines are perpendicular when slopes multiply to −1.",
      test: /straight line|slope|intercept|perpendicular distance|angle bisector|collinear/, query: "straight lines coordinate geometry slope visualized" },

    // ---------- Trigonometry ----------
    { name: "Inverse trigonometric functions", hint: "sin⁻¹x asks: which angle (in the principal range) has sine x?",
      test: /sin\^?-1|cos\^?-1|tan\^?-1|arcsin|arccos|arctan|inverse trig/, query: "inverse trigonometric functions visualized principal value" },
    { name: "Trigonometric equations", hint: "Solutions repeat every period: picture where the wave crosses the line.",
      test: /general solution|sin\s*x\s*=|cos\s*x\s*=|tan\s*x\s*=|solve.*(sin|cos|tan)/, query: "trigonometric equations general solution unit circle visualized" },
    { name: "Trigonometry (unit circle & identities)", hint: "sin and cos are the y and x coordinates of a point moving on the unit circle.",
      test: /\bsin|\bcos|\btan|\bsec|cosec|\bcot|trigono/, query: "trigonometry unit circle identities visualized" },

    // ---------- Misc ----------
    { name: "Statistics: mean, variance", hint: "Variance measures how spread out values are around the mean.",
      test: /variance|standard deviation|mean deviation|median|mode of/, query: "variance standard deviation visualized" },
    { name: "Sets & relations", hint: "Venn diagrams make unions, intersections and complements visual.",
      test: /\bsets?\b|relation|reflexive|symmetric|transitive|equivalence|venn/, query: "sets relations venn diagram visualized" },
  ];

  // ======================= PHYSICS (JEE Main + Advanced syllabus) =======================
  const PHYSICS = [
    // ---- Measurement ----
    { name: "Dimensional analysis", hint: "Both sides of a valid equation must have the same dimensions [M L T…]: a quick way to check or derive formulas.",
      test: /dimension|dimensional formula|significant figures|percentage error|least count|vernier|screw gauge/, query: "dimensional analysis physics explained visually" },
    // ---- Kinematics ----
    { name: "Projectile motion", hint: "Split it in two: constant velocity horizontally, free fall vertically. The path is a parabola.",
      test: /projectile|projected|angle of projection|horizontal range|thrown (at an angle|horizontally)|time of flight/, query: "projectile motion animation physics" },
    { name: "Relative velocity (river–boat, rain–man)", hint: "Velocity of A as seen by B is v_A − v_B; draw the vector triangle.",
      test: /river|swim|boat|rain.*umbrella|umbrella|relative velocity|relative to the (train|car|ground)/, query: "relative velocity river boat problem visualized" },
    { name: "Motion graphs", hint: "Slope of x–t is velocity; slope of v–t is acceleration; area under v–t is displacement.",
      test: /(v|x|a)\s*-\s*t graph|velocity-time|position-time|displacement-time|area under (the )?v/, query: "motion graphs velocity time graph animation" },
    { name: "Equations of motion (1D)", hint: "With constant acceleration: v = u + at, s = ut + ½at², v² = u² + 2as.",
      test: /thrown (vertically|up)|dropped from|free(ly)? fall|uniform(ly)? accelerat|retard|comes to rest|stopping distance/, query: "kinematics equations of motion animation" },
    // ---- Laws of motion ----
    { name: "Pulleys & constraint motion", hint: "The string length is fixed, so the blocks' displacements (and accelerations) are linked.",
      test: /pulley|atwood|constraint/, query: "pulley block problems constraint motion visualized" },
    { name: "Friction", hint: "Static friction adjusts up to μₛN; once sliding, kinetic friction is μₖN, opposing relative motion.",
      test: /friction(?!less)|coefficient of (static |kinetic )?friction|rough (surface|incline|horizontal)|\bμ\s*=/, query: "friction static kinetic explained animation" },
    // ---- Circular motion ----
    { name: "Circular motion", hint: "Moving in a circle needs a net inward (centripetal) force mv²/r, even at constant speed.",
      test: /circular motion|centripetal|centrifugal|banking|banked|conical pendulum|vertical circle|loop the loop|angular velocity of a/, query: "circular motion centripetal force animation" },
    // ---- Rotation (before energy/momentum: rotation questions mention both) ----
    { name: "Rolling motion", hint: "Rolling without slipping: the contact point is momentarily at rest, so v = ωR.",
      test: /rolling|rolls?\b|without slipping/, query: "rolling motion without slipping animation" },
    { name: "Rotational dynamics", hint: "Torque is to rotation what force is to straight-line motion: τ = Iα; L = Iω is conserved without external torque.",
      test: /moment of inertia|torque|angular momentum|radius of gyration|rotational|angular acceleration|rigid body/, query: "moment of inertia torque angular momentum animation" },
    // ---- Work, energy, momentum ----
    { name: "Collisions & momentum", hint: "Momentum is always conserved in a collision; kinetic energy only if it's elastic.",
      test: /collision|collide|elastic|coefficient of restitution|momentum|recoil|impulse|explod/, query: "elastic inelastic collisions momentum animation" },
    { name: "Centre of mass", hint: "The centre of mass moves as if all mass and external force were concentrated there.",
      test: /cent(re|er) of mass|\bcom\b/, query: "center of mass explained animation" },
    { name: "Work, energy & power", hint: "Net work done = change in kinetic energy; with only conservative forces, total mechanical energy stays constant.",
      test: /^(?!.*\b(gas|adiabatic|isothermal|charge)).*(work done|kinetic energy|potential energy|work.energy)|spring.*(compress|stretch)|power (delivered|of)|conservation of (mechanical )?energy/, query: "work energy theorem explained animation" },
    { name: "Newton's laws & free-body diagrams", hint: "Isolate each body, draw every force on it, then apply F = ma along each axis.",
      test: /newton'?s (first|second|third)? ?law|free.body|tension|normal (reaction|force)|inclined plane|incline|\blift\b|elevator|apparent weight/, query: "newton's laws free body diagram animation" },
    // ---- Gravitation ----
    { name: "Gravitation & orbits", hint: "Gravity supplies the centripetal force for orbits; escape speed is √2 times the orbital speed near the surface.",
      test: /gravitation|escape (velocity|speed)|orbit|satellite|kepler|geostationary|acceleration due to gravity.*(height|depth)/, query: "gravitation orbits escape velocity animation" },
    // ---- Properties of matter ----
    { name: "Fluids (pressure, buoyancy, Bernoulli)", hint: "Pressure grows with depth; buoyancy = weight of fluid displaced; faster flow → lower pressure.",
      test: /buoyan|archimedes|bernoulli|fluid|venturi|pressure at (a )?depth|hydraulic|floats?|submerged|efflux|torricelli/, query: "fluid mechanics bernoulli buoyancy animation" },
    { name: "Viscosity & surface tension", hint: "Viscosity is fluid friction (terminal velocity); surface tension makes liquid surfaces act like stretched skins.",
      test: /viscos|terminal velocity|stokes|surface tension|capillar|excess pressure|soap bubble|contact angle/, query: "surface tension viscosity explained animation" },
    { name: "Elasticity", hint: "Stress ∝ strain within the elastic limit; Young's modulus is the stiffness of the material.",
      test: /young'?s modulus|bulk modulus|stress|strain|elastic limit|elongation of (a|the) wire/, query: "stress strain young's modulus animation" },
    // ---- Oscillations & waves ----
    { name: "Simple harmonic motion", hint: "SHM is the shadow of uniform circular motion; restoring force ∝ displacement gives x = A sin ωt.",
      test: /simple harmonic|\bshm\b|oscillat|time period.*(pendulum|spring)|spring.mass|pendulum/, query: "simple harmonic motion animation circle projection" },
    { name: "Doppler effect", hint: "Moving towards a listener squeezes the waves (higher pitch); moving away stretches them.",
      test: /doppler|siren|approaching.*(frequency|whistle)|whistle/, query: "doppler effect animation" },
    { name: "Standing waves, pipes & strings", hint: "Reflected waves overlap to form nodes and antinodes; only certain wavelengths fit.",
      test: /standing wave|stationary wave|organ pipe|closed pipe|open pipe|resonance (tube|column)|harmonic|overtone|fundamental frequency|sonometer|string.*(fixed|vibrat)/, query: "standing waves harmonics animation pipes strings" },
    { name: "Beats & superposition", hint: "Two close frequencies interfere and the loudness swells and fades at f₁ − f₂.",
      test: /beats?\b|superposition/, query: "beats superposition of waves animation" },
    // ---- Thermal ----
    { name: "Thermodynamic processes", hint: "On a P–V diagram, work is the area under the curve; ΔU = Q − W ties them together.",
      test: /isothermal|adiabatic|isobaric|isochoric|first law of thermodynamics|carnot|heat engine|refrigerator|cyclic process|p.?v diagram|efficiency of (the |a )?(engine|cycle)/, query: "thermodynamic processes pv diagram animation" },
    { name: "Kinetic theory of gases", hint: "Gas pressure is molecules bouncing off walls; temperature is their average kinetic energy.",
      test: /kinetic theory|rms (speed|velocity)|degrees of freedom|mean free path|average kinetic energy of.*molecule|equipartition/, query: "kinetic theory of gases animation" },
    { name: "Heat transfer & radiation", hint: "Conduction through solids, convection by fluid flow, radiation by EM waves (∝ T⁴).",
      test: /conduct(ion|ivity)|thermal resistance|stefan|wien|newton'?s law of cooling|black ?body|radiat(ion|es).*(heat|body)|emissivity/, query: "heat transfer conduction convection radiation animation" },
    { name: "Calorimetry & thermal expansion", hint: "Heat lost = heat gained; solids expand by ΔL = αLΔT.",
      test: /calorimet|specific heat|latent heat|thermal expansion|coefficient of (linear |volume )?expansion|melts?|mixed with water/, query: "calorimetry thermal expansion explained animation" },
    // ---- Electrostatics ----
    { name: "Capacitors", hint: "A capacitor stores energy in the electric field between its plates; dielectrics increase C.",
      test: /capacit|dielectric|parallel plate/, query: "capacitor how it works animation dielectric" },
    { name: "Gauss's law & electric flux", hint: "Flux through a closed surface counts the charge inside it: pick a symmetric surface.",
      test: /gauss|electric flux|flux through|gaussian surface/, query: "gauss law electric flux visualized" },
    { name: "Electric potential & potential energy", hint: "Potential is 'height' for charges: field lines point downhill, perpendicular to equipotentials.",
      test: /electric potential|potential (difference|due to)|equipotential|electrostatic potential energy|work done in (moving|bringing) (a |the )?charge/, query: "electric potential equipotential visualized" },
    { name: "Electric field & Coulomb's law", hint: "Field lines start on + and end on −; their density shows the field strength.",
      test: /coulomb|electric field|point charges?|charges? .*placed|dipole|electrostatic force|charged (sphere|ring|rod|shell)/, query: "electric field lines coulomb law animation" },
    // ---- Current electricity ----
    { name: "Instruments: Wheatstone bridge, potentiometer, meter bridge", hint: "A balanced bridge draws no current through the galvanometer: compare resistances by null deflection.",
      test: /wheatstone|potentiometer|meter bridge|galvanometer|ammeter|voltmeter|shunt/, query: "wheatstone bridge potentiometer explained animation" },
    { name: "DC circuits & Kirchhoff's laws", hint: "Current splits at junctions (charge conserved); voltage drops around any loop add to zero (energy conserved).",
      test: /kirchhoff|resist(or|ance)|circuit|emf of (the |a )?(cell|battery)|internal resistance|\bohm|current (through|in) the|drift velocity|cells? (in|connected)/, query: "kirchhoff laws circuits animation current electricity" },
    // ---- Magnetism (EMI first: induction questions also mention "magnetic field") ----
    { name: "Electromagnetic induction", hint: "A changing magnetic flux induces an EMF; Lenz: the induced current opposes the change.",
      test: /induc(ed|tion|tance)|faraday|lenz|flux linkage|motional emf|eddy current|rod (moving|sliding)|rod .*moves/, query: "electromagnetic induction faraday lenz law animation" },
    { name: "Charged particle in a magnetic field", hint: "F = qv × B is always sideways, so the particle circles (or spirals) with r = mv/qB.",
      test: /lorentz|cyclotron|charged particle.*(magnetic|field)|(electron|proton|particle).*enters.*field|helical|velocity selector/, query: "charged particle in magnetic field animation lorentz force" },
    { name: "Magnetic field of straight current-carrying wires", hint: "Each long wire makes circles of field around it (B = μ₀i / 2πr, right-hand rule); at a point, add the fields of all the wires as vectors.",
      test: /magnetic field (at|on) (a |the )?point|field at (a |the )?point .*(wire|current)|(infinite|long|straight) (current.carrying )?wires?/, query: "magnetic field due to infinite straight current carrying wire right hand rule animation" },
    { name: "Magnetic field of currents", hint: "Currents create circular magnetic fields (right-hand rule); a solenoid makes a uniform field inside.",
      test: /biot|ampere'?s (circuital )?law|solenoid|toroid|magnetic field (at|due to|inside|at the cent(re|er))|current.carrying (wire|loop|coil)|force between.*wires|magnetic moment/, query: "magnetic field of current carrying wire solenoid animation" },
    { name: "Magnetism & matter", hint: "Materials respond to fields: dia- repel weakly, para- attract weakly, ferro- strongly (domains).",
      test: /diamagnet|paramagnet|ferromagnet|hysteresis|bar magnet|earth'?s magnet|magnetic susceptibility/, query: "diamagnetic paramagnetic ferromagnetic explained animation" },
    // ---- AC ----
    { name: "Alternating current & LCR circuits", hint: "In AC, L and C shift the current's phase; at resonance their effects cancel and current peaks.",
      test: /alternating|\bac (circuit|source|voltage)|lcr|rlc|lc oscillat|rms (value|current|voltage)|impedance|reactance|power factor|transformer|phasor/, query: "ac circuits lcr resonance phasor animation" },
    { name: "Electromagnetic waves", hint: "Oscillating E and B fields, perpendicular to each other and to the direction of travel, at speed c.",
      test: /electromagnetic waves?|em waves?|displacement current|electromagnetic spectrum/, query: "electromagnetic waves animation" },
    // ---- Optics ----
    { name: "Total internal reflection & prisms", hint: "Beyond the critical angle, light can't leave the denser medium; prisms bend and split light.",
      test: /total internal reflection|critical angle|prism|dispersion|angle of (minimum )?deviation|optical fib/, query: "total internal reflection prism animation" },
    { name: "Lenses & mirrors", hint: "Trace two easy rays (parallel → through focus, through centre → straight) to find the image.",
      test: /lens|mirror|focal length|magnification|image (formed|distance)|object (is )?placed|convex|concave|microscope|telescope|power of.*lens/, query: "lenses mirrors ray diagram animation" },
    { name: "Refraction", hint: "Light bends because it changes speed between media: n₁ sin θ₁ = n₂ sin θ₂.",
      test: /refract|snell|apparent depth|real depth/, query: "refraction of light snell's law animation" },
    { name: "Interference (YDSE)", hint: "Waves from two slits add up where path difference is nλ (bright) and cancel at (n+½)λ (dark).",
      test: /young'?s double|double.slit|\bydse\b|interference|fringe|path difference|coherent/, query: "young's double slit experiment interference animation" },
    { name: "Diffraction & polarisation", hint: "Light spreads around edges (diffraction); polarisers filter its oscillation direction (Malus: I = I₀cos²θ).",
      test: /diffraction|single slit|polari[sz]|malus|brewster|resolving power/, query: "diffraction polarization of light animation" },
    // ---- Modern physics ----
    { name: "Photoelectric effect", hint: "Light comes in photons: only photons with energy above the work function can eject electrons.",
      test: /photoelectric|work function|stopping potential|threshold (frequency|wavelength)|photocell|einstein'?s (photoelectric )?equation/, query: "photoelectric effect animation" },
    { name: "Matter waves (de Broglie)", hint: "Every moving particle has a wavelength λ = h/p.",
      test: /de broglie|matter wave|wave nature of (the )?electron|davisson/, query: "de broglie wavelength matter waves animation" },
    { name: "Bohr model & atomic spectra", hint: "Electrons jump between fixed energy levels; each jump emits or absorbs one photon of a specific colour.",
      test: /bohr|hydrogen(.like)? atom|spectral (line|series)|rydberg|lyman|balmer|paschen|energy level|excited state|ionisation energy of hydrogen/, query: "bohr model atomic spectra animation" },
    { name: "Radioactivity & nuclear physics", hint: "Each nucleus decays randomly, but a large sample halves every half-life; mass defect becomes binding energy.",
      test: /half.?life|radioactiv|decay constant|mean life|binding energy|mass defect|fission|fusion|alpha decay|beta decay|nucle(us|ar)/, query: "radioactive decay half life binding energy animation" },
    { name: "X-rays", hint: "Electrons slamming into a target give a continuous spectrum plus sharp characteristic lines (Moseley).",
      test: /x.ray|moseley|cut.?off wavelength|characteristic (x|radiation)/, query: "x ray production characteristic continuous spectrum animation" },
    { name: "Semiconductors & devices", hint: "Doping adds free electrons (n) or holes (p); a p-n junction lets current flow one way.",
      test: /semiconductor|p.n junction|diode|zener|transistor|logic gate|rectifier|doping|depletion/, query: "pn junction diode semiconductor animation" },
    // Broad rule last, so specific topics that mention "wavelength" win first.
    { name: "Wave motion", hint: "A wave carries energy, not matter: each particle oscillates while the pattern travels at v = fλ.",
      test: /travelling wave|progressive wave|wave (equation|speed|on a string)|y\s*=\s*a\s*sin|speed of sound|transverse|longitudinal|wave(length)?/, query: "wave motion transverse longitudinal animation" },
  ];

  // ======================= CHEMISTRY (JEE Main + Advanced syllabus) =======================
  const CHEMISTRY = [
    // ---- Physical chemistry ----
    { name: "Concentration terms", hint: "Molarity counts moles per litre of solution; molality per kg of solvent (temperature-independent).",
      test: /molarity|molality|normality|mole fraction|\bppm\b|mass percent|w\/w|w\/v/, query: "molarity molality concentration explained animation" },
    { name: "Mole concept & stoichiometry", hint: "A balanced equation is a recipe in moles; the limiting reagent runs out first and caps the product.",
      test: /\bmoles?\b|molar mass|avogadro|limiting reagent|stoichiometr|empirical formula|molecular formula|percentage composition|grams? of .* (react|produce|required)|at stp/, query: "mole concept stoichiometry limiting reagent animation" },
    { name: "Quantum numbers & electronic configuration", hint: "Each electron has an 'address' (n, l, m, s); orbitals fill by Aufbau, Hund and Pauli rules.",
      test: /quantum numbers?|electronic configuration|aufbau|hund|pauli|azimuthal|magnetic quantum|radial node|angular node|\bnodes?\b|orbital (shape|angular)|heisenberg|uncertainty principle/, query: "quantum numbers orbitals electron configuration animation" },
    { name: "Periodic trends", hint: "Across a period nuclear pull rises (smaller atoms, higher IE); down a group shells add (bigger atoms).",
      test: /ionization (energy|enthalpy|potential)|ionisation|electronegativity|electron (gain|affinity)|atomic (radius|size)|ionic radi|periodic (table|trend|property)|isoelectronic/, query: "periodic trends atomic radius ionization energy animation" },
    { name: "Molecular orbital theory", hint: "Atomic orbitals combine into bonding and antibonding MOs; bond order = (bonding − antibonding)/2.",
      test: /molecular orbital|\bmot\b|bond order|paramagnetic|diamagnetic|homonuclear/, query: "molecular orbital theory bond order animation" },
    { name: "Hybridisation & VSEPR shapes", hint: "Electron pairs repel and spread out as far as possible; lone pairs squeeze bond angles.",
      test: /hybridi[sz]ation|vsepr|shape of|geometry of|sp3?d?2?\b|bond angle|lone pairs?|dipole moment|see.?saw|t.shaped|square planar|trigonal|tetrahedral|octahedral/, query: "vsepr theory molecular shapes hybridization 3d animation" },
    { name: "Chemical bonding", hint: "Atoms bond to reach stable configurations by sharing (covalent) or transferring (ionic) electrons.",
      test: /ionic bond|covalent|hydrogen bond|fajan|lattice energy|resonance structure|formal charge|lewis structure|bond (length|strength|energy)/, query: "chemical bonding ionic covalent animation" },
    { name: "Gas laws & real gases", hint: "PV = nRT for ideal gases; real gases deviate because molecules have volume and attract each other.",
      test: /ideal gas|pv\s*=\s*nrt|boyle|charles|gay.?lussac|van der waals|real gas|compressibility factor|partial pressure|dalton'?s law|graham|effusion|diffusion of gas/, query: "gas laws ideal real gas animation" },
    { name: "Thermochemistry & spontaneity", hint: "ΔG = ΔH − TΔS: a reaction is spontaneous when ΔG < 0.",
      test: /isothermal|adiabatic|reversible (expansion|process)|enthalpy|\bhess\b|entropy|gibbs|spontane|bond (dissociation )?enthalp|heat of (formation|combustion|neutrali[sz]ation|reaction)|\bδh\b|\bδg\b|\bδs\b|exothermic|endothermic|internal energy/, query: "enthalpy entropy gibbs free energy explained animation" },
    { name: "Ionic equilibrium: pH, buffers, Ksp", hint: "pH = −log[H⁺]; buffers resist pH change; a salt precipitates once ionic product exceeds Ksp.",
      test: /\bph\b|\bpoh\b|pka|pkb|buffer|hydrolysis|solubility product|\bksp\b|common ion|degree of (dissociation|ionization)|titration|indicator|weak acid|weak base|ostwald/, query: "ph buffer solution ionic equilibrium animation" },
    { name: "Chemical equilibrium", hint: "At equilibrium forward and backward rates are equal; Le Chatelier: a disturbed system shifts to oppose the change.",
      test: /equilibrium constant|\bkp\b|\bkc\b|le chatelier|reaction quotient|at equilibrium|dissociat.*equilibrium/, query: "chemical equilibrium le chatelier principle animation" },
    { name: "Electrochemistry", hint: "A galvanic cell turns a redox reaction into a current; the Nernst equation shifts E with concentration.",
      test: /electrochem|nernst|cell potential|e.?cell|emf of (the )?cell|electrolysis|faraday'?s (first|second)? ?law|conductance|conductivity|kohlrausch|galvanic|daniell|electrode potential|salt bridge|molar conductivity/, query: "electrochemistry galvanic cell nernst equation animation" },
    { name: "Redox reactions", hint: "Oxidation is loss of electrons, reduction is gain; oxidation numbers track them.",
      test: /oxidation (number|state)|redox|disproportionation|oxidi[sz]ing agent|reducing agent|equivalent weight|n.factor|balanc.*(equation|reaction)/, query: "redox reactions oxidation number animation" },
    { name: "Chemical kinetics", hint: "Rate depends on concentration (rate law); for 1st order the half-life is constant; Arrhenius links k to temperature.",
      test: /rate constant|order of (the )?reaction|first.order|zero.order|second.order|activation energy|arrhenius|rate law|rate of (the )?reaction|half.?life of (the|a) reaction|molecularity|catalyst/, query: "chemical kinetics reaction rate activation energy animation" },
    { name: "Colligative properties", hint: "Adding solute particles lowers vapour pressure, raises boiling point, lowers freezing point; it counts particles, not their type.",
      test: /colligative|raoult|osmotic|elevation (of|in) boiling|depression (of|in) freezing|van'?t hoff|vapou?r pressure|azeotrope|ideal solution|abnormal molar mass/, query: "colligative properties raoult law animation" },
    { name: "Solid state", hint: "Crystals are repeating unit cells; packing efficiency and voids decide density and structure.",
      test: /unit cell|\bfcc\b|\bbcc\b|\bccp\b|\bhcp\b|packing (efficiency|fraction)|crystal (lattice|structure)|octahedral void|tetrahedral void|edge length|coordination number of|schottky|frenkel/, query: "unit cell crystal lattice packing 3d animation" },
    { name: "Surface chemistry", hint: "Adsorption is molecules sticking to a surface; colloids are particles small enough to stay suspended.",
      test: /adsorption|colloid|tyndall|micelle|freundlich|langmuir|sol\b|emulsion|coagulation|hardy.schulze/, query: "adsorption colloids surface chemistry animation" },
    // ---- Inorganic chemistry ----
    { name: "Coordination compounds & crystal field theory", hint: "Ligands split the metal's d-orbitals; the size of the split decides colour and magnetism.",
      test: /coordination|ligand|crystal field|\bcfse\b|\bcft\b|werner|chelat|complex (ion|compound)|\[\w*\(nh3\)|\[\w*\(cn\)|\(en\)|spin.only|high spin|low spin|ambidentate/, query: "crystal field theory coordination compounds animation" },
    { name: "d- and f-block elements", hint: "Partly filled d-orbitals give transition metals variable oxidation states, colour and catalytic power.",
      test: /transition (metal|element|series)|lanthan(oid|ide)|actin(oid|ide)|kmno4|k2cr2o7|permanganate|dichromate|d.block|f.block|magnetic moment of/, query: "transition metals d block elements explained animation" },
    { name: "Metallurgy", hint: "Extracting a metal = concentrate the ore, convert it (roast/calcine), reduce it, then refine.",
      test: /metallurgy|\bores?\b|roasting|calcination|smelting|ellingham|refining|froth flotation|leaching|blast furnace|extraction of/, query: "metallurgy extraction of metals animation" },
    { name: "p-block elements", hint: "Trends down groups 13–18: inert pair effect, oxoacids, interhalogens and noble-gas compounds.",
      test: /p.block|group 1[3-8]|boron|borax|diborane|silicon|silicate|nitrogen family|phosph|sulph|oxoacid|halogen|interhalogen|noble gas|xenon|xef|ozone|ammonia|nitric acid/, query: "p block elements explained animation" },
    { name: "s-block elements & hydrogen", hint: "Alkali and alkaline-earth metals lose 1–2 electrons easily; reactivity rises down the group.",
      test: /s.block|alkali (metal|earth)|sodium|potassium|calcium|magnesium|beryllium|lithium|hydrogen peroxide|hard water|washing soda|plaster of paris/, query: "s block elements alkali metals reactivity animation" },
    // ---- Organic chemistry ----
    { name: "IUPAC nomenclature", hint: "Find the longest chain with the main functional group, number it for the lowest locants, then name the branches.",
      test: /iupac|nomenclature|name of the (compound|following)|correct name/, query: "iupac nomenclature organic chemistry explained" },
    { name: "Isomerism & stereochemistry", hint: "Same formula, different arrangement: chiral molecules are non-superimposable mirror images.",
      test: /isomer|chiral|optical(ly)? activ|enantiomer|diastereomer|racemic|meso|r\/s|cis.trans|geometrical isomer|stereo|conformation|newman|fischer projection/, query: "stereoisomers chirality 3d animation organic chemistry" },
    { name: "General organic chemistry (electronic effects)", hint: "Inductive, resonance and hyperconjugation effects push electron density around and decide stability and acidity.",
      test: /inductive effect|\+i|\-i effect|resonance|mesomeric|hyperconjugation|carbocation|carbanion|free radical|acidic (strength|character)|basic (strength|character)|most (acidic|basic|stable)|electrophile|nucleophile|aromatic(ity)?|huckel/, query: "inductive effect resonance hyperconjugation carbocation stability explained" },
    { name: "Substitution & elimination (SN1, SN2, E1, E2)", hint: "SN2: backside attack in one step (inversion); SN1: carbocation first (racemisation); E2 needs anti-periplanar H.",
      test: /\bsn1\b|\bsn2\b|\be1\b|\be2\b|nucleophilic substitution|elimination|haloalkane|haloarene|alkyl halide|walden|saytzeff|zaitsev|hofmann elimination/, query: "sn1 sn2 reaction mechanism animation" },
    { name: "Hydrocarbon reactions", hint: "Alkenes add across the double bond (Markovnikov); benzene prefers substitution to keep aromaticity.",
      test: /markovnikov|peroxide|ozonolysis|alkene|alkyne|alkane|\b(eth|prop|but|pent|hex)(ene|yne)\b|acetylene|\bhbr\b|benzene|electrophilic (aromatic )?substitution|friedel|nitration|halogenation|hydroboration|wurtz|kolbe'?s electrolysis/, query: "electrophilic addition alkenes markovnikov mechanism animation" },
    { name: "Carbonyl chemistry & named reactions", hint: "The C=O carbon is electron-poor, so nucleophiles attack it: the basis of aldol, Cannizzaro and Grignard reactions.",
      test: /aldol|cannizzaro|grignard|aldehyde|ketone|carbonyl|carboxylic|esterification|clemmensen|wolff.kishner|hell.volhard|haloform|iodoform|tollens|fehling|perkin|claisen|rosenmund|stephen|etard/, query: "aldol condensation cannizzaro grignard mechanism animation" },
    { name: "Alcohols, phenols & ethers", hint: "The O–H group makes alcohols weakly acidic; phenol is more acidic because its anion is resonance-stabilised.",
      test: /alcohol|phenol|ether|lucas|reimer|tiemann|kolbe|williamson|dehydration of|hydroxyl/, query: "alcohols phenols reactions mechanism explained" },
    { name: "Amines & diazonium salts", hint: "The lone pair on N makes amines basic; diazonium salts are versatile intermediates for swapping groups on benzene.",
      test: /amine|aniline|diazonium|hofmann (bromamide|degradation)|gabriel|carbylamine|hinsberg|sandmeyer|coupling reaction|amide/, query: "amines diazonium salts reactions explained" },
    { name: "Biomolecules & polymers", hint: "Big molecules from small repeating units: sugars → carbohydrates, amino acids → proteins, monomers → polymers.",
      test: /glucose|fructose|sucrose|carbohydrate|protein|amino acid|peptide|nucleic|dna|rna|vitamin|enzyme|polymer|nylon|bakelite|terylene|rubber|monomer/, query: "biomolecules carbohydrates proteins structure animation" },
    { name: "Practical & qualitative analysis", hint: "Identify ions by tell-tale colours, precipitates and gases in systematic group tests.",
      test: /salt analysis|qualitative analysis|precipitate|flame test|brown ring|group reagent|lassaigne/, query: "qualitative salt analysis chemistry explained" },
  ];

  const RULES = { Mathematics: MATHS, Physics: PHYSICS, Chemistry: CHEMISTRY };

  // Vocabulary that gives away the subject of a question.
  const SIGNALS = {
    Physics: /adiabatic|isothermal|isobaric|heat engine|carnot|work done|velocity|acceleration|\bforce|\bmass\b|\bkg\b|m\/s|\bnewton|joule|\bwatt|\bcharge|current|voltage|\bvolt|resist|magnetic|\blens|mirror|wavelength|frequency|photon|friction|pendulum|spring|projectile|torque|momentum|collision|capacit|electric|\bohm|ampere|gravity|satellite|oscillat|refract|interference|block|pulley|particle|kinetic energy|potential energy|heat engine|nucleus|half.?life|semiconductor|diode|wave|sound|light|ray\b|\bspeed|thrown|released|incline/g,
    Chemistry: /rate constant|order (of )?(the )?reaction|first order|\bmoles?\b|molar|compound|chemical|reaction|\bph\b|\bacid|\bbase\b|\bsalt|solution|solvent|solute|orbital|\bbond|hybridi|enthalpy|entropy|oxidation|reduction|iupac|alk(ane|ene|yne)|benzene|ester|aldehyde|ketone|amine|\bions?\b|electrolys|catalyst|isomer|formula|\bstp\b|\bgas\b|precipitate|ligand|complex ion|element|metal|atomic (number|mass)|electron(ic)? configuration|carbon|oxygen|hydrogen|nitrogen|chlor|sodium|reagent|product|organic|aqueous|\baq\b|titrat|equilibrium constant/g,
    Mathematics: /complex number|integra|∫|matri|determinant|probability|f\(x\)|derivative|dy\/dx|locus|parabola|ellipse|hyperbola|circle|polynomial|equation x|roots? of|series|sequence|binomial|permutation|combination|sin\s*x|cos\s*x|tan\s*x|vectors? [a-z]\b|plane|\blim\b|limit|function|domain|range|log/g,
  };
  // Chemical formulas like H2SO4, NaCl, CH3COOH, KMnO4 (checked on the original casing).
  const FORMULA = /\b(?:[A-Z][a-z]?\d*){2,}\b|\b[A-Z][a-z]?\d\b/g;

  function detectSubject(original, n) {
    const score = {};
    for (const [s, re] of Object.entries(SIGNALS)) score[s] = (n.match(re) || []).length;
    const formulas = (original.match(FORMULA) || []).filter((f) => /\d|[A-Z].*[A-Z]/.test(f) && !/^[A-D]$/.test(f)).length;
    score.Chemistry += formulas * 2;
    const best = Object.entries(score).sort((a, b) => b[1] - a[1])[0];
    return best[1] > 0 ? { subject: best[0], sure: true } : { subject: "Mathematics", sure: false };
  }

  function normalise(q) {
    return q.toLowerCase()
      .replace(/[−–—]/g, "-").replace(/\s+/g, " ")
      .replace(/²/g, "^2").replace(/³/g, "^3");
  }

  function match(rules, n, compact) {
    for (const c of rules) if (c.test.test(n) || c.test.test(compact)) return c;
    return null;
  }

  // Returns { subject, name?, hint?, query? }: name/hint/query are missing when no rule matched.
  function detectConcept(q) {
    const n = normalise(q);
    const compact = n.replace(/\s/g, ""); // for symbol patterns like |z-1|=|z+1|
    const { subject, sure } = detectSubject(q, n);
    const hit = match(RULES[subject], n, compact);
    if (hit) return { ...hit, subject };
    if (!sure) { // no clear subject vocabulary: try every subject
      for (const [s, rules] of Object.entries(RULES)) {
        const h = match(rules, n, compact);
        if (h) return { ...h, subject: s };
      }
    }
    return { subject };
  }

  window.Concepts = { detectConcept, detectSubject: (q) => detectSubject(q, normalise(q)).subject };
})();
