package com.advansys.legal_ai_assistant.prompt;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Collectors;

public final class LegalTerminologyGlossary {

    private LegalTerminologyGlossary() {
    }

    private static final Map<String, String> EN_AR_GLOSSARY = new LinkedHashMap<>();

    static {
        // Contract fundamentals
        EN_AR_GLOSSARY.put("Agreement", "اتفاقية");
        EN_AR_GLOSSARY.put("Contract", "عقد");
        EN_AR_GLOSSARY.put("Clause", "بند");
        EN_AR_GLOSSARY.put("Provision", "نص / حكم");
        EN_AR_GLOSSARY.put("Party", "طرف");
        EN_AR_GLOSSARY.put("Parties", "الأطراف");
        EN_AR_GLOSSARY.put("Effective Date", "تاريخ السريان");
        EN_AR_GLOSSARY.put("Termination", "إنهاء");
        EN_AR_GLOSSARY.put("Term", "مدة");
        EN_AR_GLOSSARY.put("Renewal", "تجديد");

        // Obligations and rights
        EN_AR_GLOSSARY.put("Obligation", "التزام");
        EN_AR_GLOSSARY.put("Liability", "مسؤولية");
        EN_AR_GLOSSARY.put("Indemnity", "تعويض");
        EN_AR_GLOSSARY.put("Indemnification", "التعويض");
        EN_AR_GLOSSARY.put("Warranty", "ضمان");
        EN_AR_GLOSSARY.put("Representation", "إقرار");
        EN_AR_GLOSSARY.put("Covenant", "تعهد");

        // Confidentiality and IP
        EN_AR_GLOSSARY.put("Confidentiality", "السرية");
        EN_AR_GLOSSARY.put("Non-Disclosure", "عدم الإفشاء");
        EN_AR_GLOSSARY.put("Intellectual Property", "الملكية الفكرية");
        EN_AR_GLOSSARY.put("Trade Secret", "سر تجاري");
        EN_AR_GLOSSARY.put("Proprietary Information", "معلومات ملكية");

        // Financial terms
        EN_AR_GLOSSARY.put("Consideration", "العوض / المقابل");
        EN_AR_GLOSSARY.put("Compensation", "تعويض مالي");
        EN_AR_GLOSSARY.put("Liquidated Damages", "تعويضات مقطوعة");
        EN_AR_GLOSSARY.put("Penalty", "غرامة / جزاء");
        EN_AR_GLOSSARY.put("Payment", "دفعة / سداد");

        // Investment terms
        EN_AR_GLOSSARY.put("Shareholder", "مساهم");
        EN_AR_GLOSSARY.put("Equity", "حقوق ملكية");
        EN_AR_GLOSSARY.put("Preferred Stock", "أسهم ممتازة");
        EN_AR_GLOSSARY.put("Common Stock", "أسهم عادية");
        EN_AR_GLOSSARY.put("Vesting", "استحقاق");
        EN_AR_GLOSSARY.put("Liquidation Preference", "أفضلية التصفية");
        EN_AR_GLOSSARY.put("Anti-Dilution", "حماية من التخفيف");
        EN_AR_GLOSSARY.put("Dividend", "أرباح موزعة");
        EN_AR_GLOSSARY.put("Valuation", "تقييم");
        EN_AR_GLOSSARY.put("Capital", "رأس مال");

        // Dispute resolution
        EN_AR_GLOSSARY.put("Governing Law", "القانون الحاكم");
        EN_AR_GLOSSARY.put("Jurisdiction", "الاختصاص القضائي");
        EN_AR_GLOSSARY.put("Arbitration", "تحكيم");
        EN_AR_GLOSSARY.put("Mediation", "وساطة");
        EN_AR_GLOSSARY.put("Dispute Resolution", "حل النزاعات");
        EN_AR_GLOSSARY.put("Force Majeure", "القوة القاهرة");

        // Employment
        EN_AR_GLOSSARY.put("Non-Compete", "عدم المنافسة");
        EN_AR_GLOSSARY.put("Non-Solicitation", "عدم الاستقطاب");
        EN_AR_GLOSSARY.put("Severance", "مكافأة نهاية الخدمة");
        EN_AR_GLOSSARY.put("Probation Period", "فترة الاختبار");
        EN_AR_GLOSSARY.put("Notice Period", "فترة الإشعار");

        // General legal
        EN_AR_GLOSSARY.put("Amendment", "تعديل");
        EN_AR_GLOSSARY.put("Assignment", "إحالة / تنازل");
        EN_AR_GLOSSARY.put("Waiver", "تنازل");
        EN_AR_GLOSSARY.put("Severability", "قابلية الفصل");
        EN_AR_GLOSSARY.put("Entire Agreement", "الاتفاقية الكاملة");
    }

    public static Map<String, String> getGlossary() {
        return Map.copyOf(EN_AR_GLOSSARY);
    }

    public static String formatAsSystemPrompt() {
        String glossaryTable = EN_AR_GLOSSARY.entrySet().stream()
            .map(e -> "- " + e.getKey() + " → " + e.getValue())
            .collect(Collectors.joining("\n"));

        return """
            ## Legal Terminology Glossary (EN ↔ AR)
            
            Use the following standardized translations for legal terms. \
            Always prefer these translations over alternatives to ensure consistency:
            
            %s
            """.formatted(glossaryTable);
    }
}
