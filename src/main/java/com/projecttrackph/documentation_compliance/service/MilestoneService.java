package com.projecttrackph.documentation_compliance.service;

import com.projecttrackph.documentation_compliance.entity.*;
import com.projecttrackph.documentation_compliance.repository.DocumentRepository;
import com.projecttrackph.documentation_compliance.repository.MilestoneRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.*;

@Service
public class MilestoneService {
    private static final Comparator<Milestone> SEQUENCE_COMPARATOR = Comparator
            .comparing(Milestone::getSequenceOrder, Comparator.nullsLast(Comparator.naturalOrder()))
            .thenComparing(Milestone::getDueDate, Comparator.nullsLast(Comparator.naturalOrder()))
            .thenComparing(Milestone::getId, Comparator.nullsLast(Comparator.naturalOrder()));

    private static final Map<String, List<MilestonePlanItem>> PRESET_PLANS = Map.ofEntries(
            Map.entry("PRE-01", List.of(
                    new MilestonePlanItem("Geotechnical survey & bridge permits", "Complete soil/hydrological studies, DPWH design review, and bridge construction permits."),
                    new MilestonePlanItem("Abutments, piers & foundation piling", "Construct bridge abutments, piers, and deep foundation piling."),
                    new MilestonePlanItem("Superstructure & deck erection", "Install girders, deck slab, bearings, and structural steel or concrete works."),
                    new MilestonePlanItem("Load testing, safety barriers & handover", "Complete guardrails, approach paving, load testing, and final bridge handover."))),
            Map.entry("PRE-02", List.of(
                    new MilestonePlanItem("Right-of-way & road alignment clearances", "Secure right-of-way clearances, LGU permits, and traffic management plan."),
                    new MilestonePlanItem("Clearing, subgrade & drainage earthworks", "Complete site clearing, excavation, embankment, and roadside drainage."),
                    new MilestonePlanItem("Sub-base, base course & paving", "Lay aggregate sub-base/base layers and complete asphalt or concrete paving."),
                    new MilestonePlanItem("Road markings, signage & final turnover", "Install traffic signs, lane markings, guardrails, and conduct final road inspection."))),
            Map.entry("PRE-03", List.of(
                    new MilestonePlanItem("Traffic diversion & structural permits", "Approve multi-level structural designs, utility relocation, and traffic rerouting."),
                    new MilestonePlanItem("Ramp foundations & viaduct columns", "Construct bored piles, pile caps, and elevated pier columns."),
                    new MilestonePlanItem("Elevated span & ramp deck assembly", "Launch precast box girders/steel spans and cast interchange decks."),
                    new MilestonePlanItem("Lighting, expansion joints & commissioning", "Install expansion joints, lighting, signage, and complete load and safety handover."))),
            Map.entry("PRE-04", List.of(
                    new MilestonePlanItem("Geological survey & tunneling safety clearance", "Finalize rock/soil instrumentation, ventilation design, and excavation permits."),
                    new MilestonePlanItem("Portal excavation & initial ground support", "Excavate tunnel portals and install shotcrete, rock bolts, and shoring."),
                    new MilestonePlanItem("Main bore excavation & waterproof lining", "Complete tunnel boring/excavation, waterproofing membrane, and concrete lining."),
                    new MilestonePlanItem("Ventilation, fire safety & tunnel handover", "Commission ventilation, emergency lighting, fire suppression, and safety handover."))),
            Map.entry("PRE-05", List.of(
                    new MilestonePlanItem("Corridor clearance & rail safety approvals", "Secure rail corridor clearances, environmental compliance, and safety plan."),
                    new MilestonePlanItem("Civil trackbed, viaduct & station shell", "Construct trackbed earthworks, viaduct piers, and station structural shells."),
                    new MilestonePlanItem("Track laying, power & signaling installation", "Install sleepers, rails, traction power, and signaling/communications systems."),
                    new MilestonePlanItem("Trial runs, safety certification & handover", "Complete rolling-stock test runs, system integration, and operational handover."))),
            Map.entry("PRE-06", List.of(
                    new MilestonePlanItem("Marine survey, PPA & environmental permits", "Secure port authority approvals, bathymetric survey, and environmental clearance."),
                    new MilestonePlanItem("Dredging, reclamation & marine piling", "Complete harbor dredging, seawall/reclamation works, and marine pile driving."),
                    new MilestonePlanItem("Wharf deck, fenders & terminal utilities", "Construct concrete wharf deck, install mooring bollards/fenders, and port utilities."),
                    new MilestonePlanItem("Berthing inspection & port commissioning", "Verify berth depth, navigational aids, and complete port facility turnover."))),
            Map.entry("PRE-07", List.of(
                    new MilestonePlanItem("CAAP aviation clearance & master site plan", "Obtain civil aviation clearances, obstacle limitation review, and site permits."),
                    new MilestonePlanItem("Runway grading, drainage & apron earthworks", "Complete airfield grading, stormwater drainage, and taxiway/apron sub-base."),
                    new MilestonePlanItem("Runway paving & airside lighting", "Complete high-strength runway/apron paving, airfield markings, and AGL lighting."),
                    new MilestonePlanItem("Navigational aids testing & airfield handover", "Calibrate navigation/safety systems and complete aviation authority handover."))),
            Map.entry("PRE-08", List.of(
                    new MilestonePlanItem("Hydrological study & DENR/riverbank clearances", "Finalize flood modeling, riverbank easements, and environmental permits."),
                    new MilestonePlanItem("Cofferdamming & channel excavation", "Install temporary cofferdams, desilting, and riverbank channel shaping."),
                    new MilestonePlanItem("Revetment wall, gabions & dike construction", "Build sheet-pile revetments, concrete floodwalls, and slope protection."),
                    new MilestonePlanItem("Hydraulic inspection & flood-mitigation turnover", "Inspect scour protection and drainage outlets and complete project handover."))),
            Map.entry("PRE-09", List.of(
                    new MilestonePlanItem("Catchment survey & utility coordination", "Map stormwater catchment, underground utilities, and excavation permits."),
                    new MilestonePlanItem("Trench excavation & shoring setup", "Excavate drainage trenches, install shoring, and manage street traffic controls."),
                    new MilestonePlanItem("Culvert, pipe laying & manhole works", "Install reinforced concrete pipes/box culverts, catch basins, and manholes."),
                    new MilestonePlanItem("Flow testing, backfilling & road restoration", "Conduct flow/leak tests, backfill trenches, restore pavement, and hand over."))),
            Map.entry("PRE-10", List.of(
                    new MilestonePlanItem("Watershed permit & dam safety review", "Secure water rights, geological/dam safety review, and environmental clearance."),
                    new MilestonePlanItem("Diversion channel & dam foundation grouting", "Construct river diversion works and complete cutoff trench and foundation grouting."),
                    new MilestonePlanItem("Embankment, spillway & main canal works", "Build dam body, spillway gates, intake structure, and primary irrigation canals."),
                    new MilestonePlanItem("Impoundment test & irrigation commissioning", "Test spillway/intake gates, verify canal flow, and hand over to operators."))),
            Map.entry("PRE-11", List.of(
                    new MilestonePlanItem("Source water permit & sanitary survey", "Secure water source extraction permits, water quality baseline, and pipeline permits."),
                    new MilestonePlanItem("Intake, treatment plant & reservoir civil works", "Construct water intake, treatment basins, and storage tank/reservoir structure."),
                    new MilestonePlanItem("Transmission & distribution pipeline installation", "Lay main and distribution pipes, thrust blocks, valves, and service connections."),
                    new MilestonePlanItem("Pressure testing, disinfection & commissioning", "Perform hydrostatic pressure tests, chlorination, potability testing, and handover."))),
            Map.entry("PRE-12", List.of(
                    new MilestonePlanItem("Effluent discharge permit & site clearances", "Obtain environmental compliance, discharge standards approval, and plant permits."),
                    new MilestonePlanItem("Excavation & treatment tank civil works", "Construct aeration basins, clarifiers, digesters, and pump station structures."),
                    new MilestonePlanItem("Mechanical aeration, piping & odor control", "Install blowers, pumps, screening equipment, piping, and electrical controls."),
                    new MilestonePlanItem("Effluent lab testing & plant commissioning", "Run biological commissioning, verify DENR effluent standards, and hand over."))),
            Map.entry("PRE-13", List.of(
                    new MilestonePlanItem("Lot survey, architectural plans & building permit", "Approve floor/structural plans, zoning clearance, and municipal building permit."),
                    new MilestonePlanItem("Excavation, footings & structural framing", "Complete foundation footings, columns, beams, and roof framing."),
                    new MilestonePlanItem("Masonry, roofing, plumbing & electrical rough-in", "Finish exterior/interior walls, roof installation, and MEP rough-ins."),
                    new MilestonePlanItem("Interior finishes, occupancy check & turnover", "Complete plastering, painting, fixtures, utility testing, and owner turnover."))),
            Map.entry("PRE-14", List.of(
                    new MilestonePlanItem("DHSUD development permit & site masterplan", "Secure subdivision development permits, land conversion, and environmental clearance."),
                    new MilestonePlanItem("Land grading, road network & drainage earthworks", "Clear and grade lots, construct internal road sub-base, and storm drainage."),
                    new MilestonePlanItem("Utilities, perimeter fence & community amenities", "Install water/power distribution, street lighting, perimeter walls, and open spaces."),
                    new MilestonePlanItem("Final subdivision inspection & turnover", "Complete road paving, utility energization, and regulatory acceptance."))),
            Map.entry("PRE-15", List.of(
                    new MilestonePlanItem("High-rise structural, ECC & height permits", "Secure deep-excavation, structural peer review, fire, and aviation height clearances."),
                    new MilestonePlanItem("Deep foundation, basement & shoring works", "Complete diaphragm/sheet piles, bored piles, and multi-level basement structure."),
                    new MilestonePlanItem("Tower core, structural floors & facade", "Erect upper tower floor slabs, curtain wall/facade, and vertical MEP risers."),
                    new MilestonePlanItem("Elevator, fire-life safety testing & occupancy", "Test elevators, fire sprinklers, emergency power, and obtain occupancy permit."))),
            Map.entry("PRE-16", List.of(
                    new MilestonePlanItem("Commercial zoning, traffic & fire safety permits", "Approve commercial building plans, parking/traffic impact, and BFP fire clearance."),
                    new MilestonePlanItem("Foundation, podium & steel/concrete framing", "Complete foundation works, retail podium slabs, and long-span structural framing."),
                    new MilestonePlanItem("Facade, HVAC, escalators & fire protection", "Install building envelope, centralized HVAC, vertical transport, and fire systems."),
                    new MilestonePlanItem("Life-safety inspection & commercial handover", "Complete BFP/LGU occupancy inspection, tenant readiness, and handover."))),
            Map.entry("PRE-17", List.of(
                    new MilestonePlanItem("Building permit & workplace code approvals", "Finalize architectural/MEP plans, fire safety evaluation, and building permit."),
                    new MilestonePlanItem("Foundation & multi-story structural shell", "Construct foundation, structural frame, floor decks, and core stair/lift shafts."),
                    new MilestonePlanItem("Curtain wall, MEP systems & IT backbone", "Install facade glazing, HVAC, power backup, structured cabling, and fire sprinklers."),
                    new MilestonePlanItem("Systems balancing, occupancy & handover", "Commission MEP/BMS controls, pass occupancy inspection, and hand over."))),
            Map.entry("PRE-18", List.of(
                    new MilestonePlanItem("DOH facility permit & clinical layout approval", "Obtain DOH license-to-construct, radiation/bio-safety, and building permits."),
                    new MilestonePlanItem("Structural frame & specialized containment", "Build structural shell, imaging shielding, and sterile/isolation zones."),
                    new MilestonePlanItem("Medical gas, cleanroom HVAC & backup power", "Install medical gas piping, HEPA/negative-pressure HVAC, and hospital-grade gensets."),
                    new MilestonePlanItem("Clinical systems validation & DOH handover", "Certify medical gas/air quality, infection control compliance, and facility handover."))),
            Map.entry("PRE-19", List.of(
                    new MilestonePlanItem("DepEd/CHED standard design & site permits", "Approve standard classroom structural plans, seismic compliance, and site permits."),
                    new MilestonePlanItem("Foundation & classroom structural frame", "Construct reinforced concrete footings, columns, beams, and stairwell safety frames."),
                    new MilestonePlanItem("Classrooms, sanitation & electrical/ventilation", "Finish classroom walls, roofing, natural lighting/ventilation, and sanitary facilities."),
                    new MilestonePlanItem("Safety inspection & school readiness handover", "Verify accessibility ramps, fire extinguishers, structural safety, and hand over."))),
            Map.entry("PRE-20", List.of(
                    new MilestonePlanItem("Industrial zoning, fire & environmental permits", "Secure industrial/PEZA permits, hazmat/fire plan, and building approvals."),
                    new MilestonePlanItem("High-load slab foundation & steel erection", "Prepare heavy-duty slab-on-grade, anchor bolts, and pre-engineered steel portal frames."),
                    new MilestonePlanItem("Roofing, loading bays & industrial utilities", "Install insulated cladding, dock levelers, high-bay lighting, and fire suppression."),
                    new MilestonePlanItem("Floor flatness, safety & plant commissioning", "Test fire pumps/racking clearance, electrical load, and hand over facility."))),
            Map.entry("PRE-21", List.of(
                    new MilestonePlanItem("DOE solar service contract & grid impact study", "Secure DOE/ERC clearances, land lease/conversion, and grid connection approval."),
                    new MilestonePlanItem("Site grading, fencing & array mounting piles", "Clear solar farm site, install perimeter security, and drive PV mounting racks."),
                    new MilestonePlanItem("PV module, inverter & DC/AC cabling", "Mount solar panels, inverters, combiner boxes, and trench cabling."),
                    new MilestonePlanItem("Substation tie-in, testing & grid energization", "Complete IV-curve/insulation tests, synchronization, and commercial energization."))),
            Map.entry("PRE-22", List.of(
                    new MilestonePlanItem("Wind resource, aviation & ECC clearances", "Finalize wind micro-siting, aviation height permit, and environmental approvals."),
                    new MilestonePlanItem("Access roads, crane pads & turbine foundations", "Build heavy-haul access roads, crane hardstands, and reinforced turbine foundations."),
                    new MilestonePlanItem("Tower erection, nacelle & rotor installation", "Erect tubular towers, lift nacelles/generators, and assemble turbine blades."),
                    new MilestonePlanItem("SCADA testing, grid sync & wind commissioning", "Run turbine reliability tests, SCADA integration, and grid commissioning."))),
            Map.entry("PRE-23", List.of(
                    new MilestonePlanItem("Grid corridor, right-of-way & ERC permits", "Secure transmission corridor ROW, NGCP/utility approvals, and safety clearances."),
                    new MilestonePlanItem("Switchyard earthworks & tower/equipment pads", "Complete substation grading, grounding grid, and transformer/tower foundations."),
                    new MilestonePlanItem("Transformers, switchgear & line stringing", "Erect transmission towers, string conductors, and install transformers/breakers."),
                    new MilestonePlanItem("Relay protection testing & energization", "Perform high-voltage testing, protection relay calibration, and energization."))),
            Map.entry("PRE-24", List.of(
                    new MilestonePlanItem("NTC/DICT tower permit & structural wind check", "Secure aviation/NTC permits, barangay/LGU clearances, and wind-load design."),
                    new MilestonePlanItem("Tower foundation pad & earthing system", "Excavate and cast reinforced tower foundation and install lightning/grounding grid."),
                    new MilestonePlanItem("Steel mast erection & RF/power equipment", "Erect lattice/monopole tower, mount antennas, microwave dishes, and backup power."),
                    new MilestonePlanItem("RF signal verification & site acceptance", "Test signal coverage, aviation obstruction lights, and complete site acceptance.")))
    );

    private final MilestoneRepository milestones;
    private final DocumentRepository documents;
    private final AuditService audit;

    public MilestoneService(MilestoneRepository milestones, DocumentRepository documents, AuditService audit) {
        this.milestones = milestones;
        this.documents = documents;
        this.audit = audit;
    }

    public List<Milestone> forProject(Project p) {
        List<Milestone> list = new ArrayList<>(milestones.findByProjectOrderBySequenceOrderAscDueDateAscIdAsc(p));
        list.sort(SEQUENCE_COMPARATOR);
        return list;
    }

    /** Creates a project-specific sequential milestone plan once when a project has none yet. */
    @Transactional
    public List<Milestone> ensureDefaultPlan(Project project) {
        List<Milestone> existing = forProject(project);
        if (!existing.isEmpty()) return existing;

        LocalDate start = project.getStartDate() == null ? LocalDate.now() : project.getStartDate();
        LocalDate end = project.getTargetDate() == null || project.getTargetDate().isBefore(start)
                ? start.plusDays(30) : project.getTargetDate();
        long durationDays = ChronoUnit.DAYS.between(start, end);
        List<MilestonePlanItem> plan = planFor(project);
        int[] schedulePercentages = {15, 40, 75, 100};
        List<Milestone> generated = new ArrayList<>();
        for (int i = 0; i < plan.size(); i++) {
            MilestonePlanItem item = plan.get(i);
            Milestone milestone = new Milestone();
            milestone.setProject(project);
            milestone.setSequenceOrder(i + 1);
            milestone.setTitle(item.title());
            milestone.setDescription(item.description());
            long offsetDays = Math.round(durationDays * schedulePercentages[i] / 100.0);
            milestone.setDueDate(start.plusDays(offsetDays));
            milestone.setStatus(MilestoneStatus.PENDING);
            generated.add(milestone);
        }
        List<Milestone> saved = milestones.saveAll(generated);
        audit.log(AuditAction.PROJECT_UPDATED, "Generated project-specific milestone plan", "Project", project.getId());
        return saved;
    }

    private List<MilestonePlanItem> planFor(Project project) {
        if (project.getPresetId() != null && PRESET_PLANS.containsKey(project.getPresetId())) {
            return PRESET_PLANS.get(project.getPresetId());
        }
        String normalizedCategory = project.getCategory() == null ? "" : project.getCategory().toLowerCase(Locale.ROOT);
        String scopeHint = project.getImplementationScope() != null && !project.getImplementationScope().isBlank()
                ? " (" + project.getImplementationScope().trim() + ")"
                : "";
        String titleLabel = project.getTitle() != null && !project.getTitle().isBlank()
                ? project.getTitle().trim()
                : "Project";

        if (normalizedCategory.contains("transport")) return List.of(
                new MilestonePlanItem("Permits & traffic control plan" + scopeHint, "Confirm transport permits, right-of-way clearances, and traffic controls for " + titleLabel + "."),
                new MilestonePlanItem("Site mobilization & safety setup", "Prepare work zones, safety barriers, and heavy equipment staging."),
                new MilestonePlanItem("Main civil works & inspection", "Complete primary transport works and record structural inspection proof."),
                new MilestonePlanItem("Final safety audit & handover", "Resolve punch-list items and document operational handover."));
        if (normalizedCategory.contains("water")) return List.of(
                new MilestonePlanItem("Hydrological design & water permits" + scopeHint, "Confirm approved hydraulic plans, clearances, and water permits for " + titleLabel + "."),
                new MilestonePlanItem("Excavation & site safety preparation", "Prepare site access, dewatering/shoring, and safety controls."),
                new MilestonePlanItem("Hydraulic structure & pipeline works", "Build the water system components and record inspection evidence."),
                new MilestonePlanItem("Flow/pressure testing & commissioning", "Test completed water works and submit commissioning proof."));
        if (normalizedCategory.contains("building")) return List.of(
                new MilestonePlanItem("Architectural plans & building permits" + scopeHint, "Confirm approved plans, fire safety evaluation, and building permits for " + titleLabel + "."),
                new MilestonePlanItem("Foundation & structural framing", "Prepare the site and complete foundation and primary framing works."),
                new MilestonePlanItem("Envelope, MEP & interior works", "Complete masonry/cladding, mechanical/electrical/plumbing, and safety inspections."),
                new MilestonePlanItem("Occupancy inspection & handover", "Resolve punch-list items and document occupancy clearance."));
        if (normalizedCategory.contains("energy") || normalizedCategory.contains("power") || normalizedCategory.contains("solar")) return List.of(
                new MilestonePlanItem("Energy permits & grid clearances" + scopeHint, "Secure DOE/ERC clearances and grid connection approvals for " + titleLabel + "."),
                new MilestonePlanItem("Civil pads & mounting infrastructure", "Prepare site grading, earthing grid, and structural equipment pads."),
                new MilestonePlanItem("Generation/power equipment installation", "Install power equipment, cabling, inverters/transformers, and protection gear."),
                new MilestonePlanItem("Protection testing & grid energization", "Verify insulation, protection relays, and commissioning handover."));
        if (normalizedCategory.contains("utilit") || normalizedCategory.contains("telecom")) return List.of(
                new MilestonePlanItem("Utility/NTC permits & corridor clearance" + scopeHint, "Confirm regulatory permits, LGU clearances, and right-of-way for " + titleLabel + "."),
                new MilestonePlanItem("Foundation & underground/earthing works", "Complete trenching/foundation pads and grounding protection."),
                new MilestonePlanItem("Network equipment & line installation", "Erect structures, install cables/antennas/utilities, and configure systems."),
                new MilestonePlanItem("Signal/load verification & acceptance", "Verify service coverage, safety compliance, and final site acceptance."));
        return List.of(
                new MilestonePlanItem(titleLabel + " — Kickoff & regulatory clearances", "Confirm project scope, assigned team, and initial permits" + scopeHint + "."),
                new MilestonePlanItem(titleLabel + " — Resource mobilization & setup", "Complete site/workplace preparation, safety briefing, and baseline setup."),
                new MilestonePlanItem(titleLabel + " — Core execution & verification", "Deliver primary project outputs and upload progress verification proof."),
                new MilestonePlanItem(titleLabel + " — Final compliance review & handover", "Resolve remaining findings and submit final completion evidence."));
    }

    private record MilestonePlanItem(String title, String description) {}

    public boolean hasApprovedApplicant(Project project) {
        if (project == null || project.getId() == null) return false;
        List<Document> projectDocs = documents.findByProjectWithUploader(project);
        if (projectDocs.isEmpty()) return false;
        Map<Long, List<Document>> byApplicant = new HashMap<>();
        for (Document doc : projectDocs) {
            AppUser uploader = doc.getUploadedBy();
            if (uploader == null || uploader.getId() == null || uploader.getRole() != Role.USER) continue;
            byApplicant.computeIfAbsent(uploader.getId(), ignored -> new ArrayList<>()).add(doc);
        }
        return byApplicant.values().stream().anyMatch(this::allActiveDocumentsApproved);
    }

    private boolean allActiveDocumentsApproved(List<Document> applicantDocs) {
        if (applicantDocs.isEmpty()) return false;
        Map<Long, Document> latestByRequirement = new HashMap<>();
        List<Document> activeDocs = new ArrayList<>();
        for (Document doc : applicantDocs) {
            if (doc.getRequirement() == null) {
                activeDocs.add(doc);
                continue;
            }
            Long reqId = doc.getRequirement().getId();
            Document existing = latestByRequirement.get(reqId);
            if (existing == null || doc.getVersion() > existing.getVersion()
                    || (doc.getVersion() == existing.getVersion() && doc.getId() > existing.getId())) {
                latestByRequirement.put(reqId, doc);
            }
        }
        activeDocs.addAll(latestByRequirement.values());
        return !activeDocs.isEmpty() && activeDocs.stream().allMatch(d -> d.getStatus() == DocumentStatus.APPROVED);
    }

    public Map<Long, Boolean> lockStates(Project project, List<Milestone> orderedMilestones) {
        Map<Long, Boolean> locked = new LinkedHashMap<>();
        boolean previousDone = hasApprovedApplicant(project);
        for (Milestone milestone : orderedMilestones) {
            boolean isLocked = milestone.getStatus() != MilestoneStatus.COMPLETED && !previousDone;
            locked.put(milestone.getId(), isLocked);
            if (milestone.getStatus() != MilestoneStatus.COMPLETED) {
                previousDone = false;
            }
        }
        return locked;
    }

    public boolean isLocked(Project project, Milestone milestone) {
        List<Milestone> ordered = forProject(project);
        Map<Long, Boolean> states = lockStates(project, ordered);
        return Boolean.TRUE.equals(states.get(milestone.getId()));
    }

    public Optional<Milestone> currentUnlockedMilestone(Project project, List<Milestone> orderedMilestones) {
        Map<Long, Boolean> states = lockStates(project, orderedMilestones);
        return orderedMilestones.stream()
                .filter(m -> !Boolean.TRUE.equals(states.get(m.getId())))
                .filter(m -> m.getStatus() != MilestoneStatus.COMPLETED)
                .findFirst();
    }

    @Transactional
    public void deleteForProject(Project project) {
        milestones.deleteAll(forProject(project));
    }

    @Transactional
    public Milestone add(Project p, String title, String description, LocalDate dueDate) {
        List<Milestone> existing = forProject(p);
        int nextOrder = existing.stream()
                .map(Milestone::getSequenceOrder)
                .filter(Objects::nonNull)
                .max(Integer::compareTo)
                .orElse(existing.size()) + 1;
        Milestone m = new Milestone();
        m.setProject(p);
        m.setSequenceOrder(nextOrder);
        m.setTitle(title);
        m.setDescription(description);
        m.setDueDate(dueDate);
        Milestone saved = milestones.save(m);
        audit.log(AuditAction.REQUIREMENT_CREATED, "Added milestone: " + title, "Milestone", saved.getId());
        return saved;
    }

    @Transactional
    public void update(Long id, MilestoneStatus status) {
        Milestone m = milestones.findById(id).orElseThrow(() -> new IllegalArgumentException("Milestone not found."));
        List<Milestone> ordered = forProject(m.getProject());
        Map<Long, Boolean> locked = lockStates(m.getProject(), ordered);
        if ((status == MilestoneStatus.IN_PROGRESS || status == MilestoneStatus.COMPLETED)
                && Boolean.TRUE.equals(locked.get(m.getId()))) {
            if (!hasApprovedApplicant(m.getProject())) {
                throw new IllegalArgumentException("Milestones are locked until at least one applicant has all submitted files approved by an administrator.");
            }
            throw new IllegalArgumentException("This milestone is locked until the previous milestone is completed.");
        }
        if (status != MilestoneStatus.COMPLETED) {
            int idx = -1;
            for (int i = 0; i < ordered.size(); i++) {
                if (ordered.get(i).getId().equals(m.getId())) {
                    idx = i;
                    break;
                }
            }
            if (idx >= 0) {
                for (int j = idx + 1; j < ordered.size(); j++) {
                    Milestone next = ordered.get(j);
                    if (next.getStatus() == MilestoneStatus.IN_PROGRESS || next.getStatus() == MilestoneStatus.COMPLETED) {
                        throw new IllegalArgumentException("Cannot revert this milestone because a subsequent milestone is already active or completed.");
                    }
                }
            }
        }
        m.setStatus(status);
        milestones.save(m);
        audit.log(AuditAction.PROJECT_UPDATED, "Updated milestone '" + m.getTitle() + "' to " + status, "Milestone", m.getId());
    }

    public int progress(Project p) {
        List<Milestone> list = forProject(p);
        if (list.isEmpty()) return 0;
        int totalPercent = list.stream().mapToInt(m -> switch (m.getStatus()) {
            case PENDING, BLOCKED -> 0;
            case IN_PROGRESS -> 50;
            case COMPLETED -> 100;
        }).sum();
        return (int) Math.round((double) totalPercent / list.size());
    }
}
