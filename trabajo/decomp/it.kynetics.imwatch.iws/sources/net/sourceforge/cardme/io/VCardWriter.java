package net.sourceforge.cardme.io;

import java.io.UnsupportedEncodingException;
import java.nio.charset.Charset;
import java.util.Iterator;
import net.sourceforge.cardme.util.Base64Wrapper;
import net.sourceforge.cardme.util.ISOFormat;
import net.sourceforge.cardme.util.ISOUtils;
import net.sourceforge.cardme.util.VCardUtils;
import net.sourceforge.cardme.vcard.EncodingType;
import net.sourceforge.cardme.vcard.VCard;
import net.sourceforge.cardme.vcard.VCardType;
import net.sourceforge.cardme.vcard.VCardVersion;
import net.sourceforge.cardme.vcard.errors.ErrorSeverity;
import net.sourceforge.cardme.vcard.errors.VCardBuildException;
import net.sourceforge.cardme.vcard.errors.VCardError;
import net.sourceforge.cardme.vcard.errors.VCardErrorHandling;
import net.sourceforge.cardme.vcard.errors.VCardException;
import net.sourceforge.cardme.vcard.features.AddressFeature;
import net.sourceforge.cardme.vcard.features.AgentFeature;
import net.sourceforge.cardme.vcard.features.BeginFeature;
import net.sourceforge.cardme.vcard.features.BirthdayFeature;
import net.sourceforge.cardme.vcard.features.CategoriesFeature;
import net.sourceforge.cardme.vcard.features.ClassFeature;
import net.sourceforge.cardme.vcard.features.DisplayableNameFeature;
import net.sourceforge.cardme.vcard.features.EmailFeature;
import net.sourceforge.cardme.vcard.features.EndFeature;
import net.sourceforge.cardme.vcard.features.ExtendedFeature;
import net.sourceforge.cardme.vcard.features.FormattedNameFeature;
import net.sourceforge.cardme.vcard.features.GeographicPositionFeature;
import net.sourceforge.cardme.vcard.features.IMPPFeature;
import net.sourceforge.cardme.vcard.features.KeyFeature;
import net.sourceforge.cardme.vcard.features.LabelFeature;
import net.sourceforge.cardme.vcard.features.LogoFeature;
import net.sourceforge.cardme.vcard.features.MailerFeature;
import net.sourceforge.cardme.vcard.features.NameFeature;
import net.sourceforge.cardme.vcard.features.NicknameFeature;
import net.sourceforge.cardme.vcard.features.NoteFeature;
import net.sourceforge.cardme.vcard.features.OrganizationFeature;
import net.sourceforge.cardme.vcard.features.PhotoFeature;
import net.sourceforge.cardme.vcard.features.ProductIdFeature;
import net.sourceforge.cardme.vcard.features.ProfileFeature;
import net.sourceforge.cardme.vcard.features.RevisionFeature;
import net.sourceforge.cardme.vcard.features.RoleFeature;
import net.sourceforge.cardme.vcard.features.SortStringFeature;
import net.sourceforge.cardme.vcard.features.SoundFeature;
import net.sourceforge.cardme.vcard.features.SourceFeature;
import net.sourceforge.cardme.vcard.features.TelephoneFeature;
import net.sourceforge.cardme.vcard.features.TimeZoneFeature;
import net.sourceforge.cardme.vcard.features.TitleFeature;
import net.sourceforge.cardme.vcard.features.TypeTools;
import net.sourceforge.cardme.vcard.features.UIDFeature;
import net.sourceforge.cardme.vcard.features.URLFeature;
import net.sourceforge.cardme.vcard.features.VersionFeature;
import net.sourceforge.cardme.vcard.types.parameters.AddressParameterType;
import net.sourceforge.cardme.vcard.types.parameters.BirthdayParameterType;
import net.sourceforge.cardme.vcard.types.parameters.EmailParameterType;
import net.sourceforge.cardme.vcard.types.parameters.ExtendedParameterType;
import net.sourceforge.cardme.vcard.types.parameters.IMPPParameterType;
import net.sourceforge.cardme.vcard.types.parameters.LabelParameterType;
import net.sourceforge.cardme.vcard.types.parameters.TelephoneParameterType;
import net.sourceforge.cardme.vcard.types.parameters.TimeZoneParameterType;
import net.sourceforge.cardme.vcard.types.parameters.URLParameterType;
import net.sourceforge.cardme.vcard.types.parameters.XAddressParameterType;
import net.sourceforge.cardme.vcard.types.parameters.XEmailParameterType;
import net.sourceforge.cardme.vcard.types.parameters.XIMPPParameterType;
import net.sourceforge.cardme.vcard.types.parameters.XLabelParameterType;
import net.sourceforge.cardme.vcard.types.parameters.XTelephoneParameterType;
import net.sourceforge.cardme.vcard.types.parameters.XURLParameterType;
import org.apache.commons.codec.EncoderException;
import org.apache.commons.codec.net.QuotedPrintableCodec;

/* loaded from: classes.dex */
public class VCardWriter {
    private BinaryFoldingScheme binaryFoldingScheme;
    private CompatibilityMode compatMode;
    private String eol;
    private FoldingScheme foldingScheme;
    private boolean isThrowsExceptions;
    private VCardVersion outputVersion;
    private QuotedPrintableCodec qpCodec;
    private VCard vcard;

    public VCardWriter() throws VCardException {
        this(null, null, null, null);
    }

    public VCardWriter(VCardVersion vCardVersion) throws VCardException {
        this(vCardVersion, null, null, null);
    }

    public VCardWriter(VCardVersion vCardVersion, CompatibilityMode compatibilityMode) throws VCardException {
        this(vCardVersion, null, null, compatibilityMode);
    }

    public VCardWriter(VCardVersion vCardVersion, FoldingScheme foldingScheme, BinaryFoldingScheme binaryFoldingScheme) throws VCardException {
        this(vCardVersion, foldingScheme, binaryFoldingScheme, null);
    }

    public VCardWriter(VCardVersion vCardVersion, FoldingScheme foldingScheme, BinaryFoldingScheme binaryFoldingScheme, CompatibilityMode compatibilityMode) throws VCardException {
        this.vcard = null;
        this.outputVersion = null;
        this.foldingScheme = null;
        this.binaryFoldingScheme = null;
        this.compatMode = null;
        this.isThrowsExceptions = true;
        this.qpCodec = null;
        this.eol = VCardUtils.CRLF;
        setOutputVersion(vCardVersion);
        setFoldingScheme(foldingScheme);
        setBinaryfoldingScheme(binaryFoldingScheme);
        setCompatibilityMode(compatibilityMode);
    }

    /* JADX WARN: Can't fix incorrect switch cases order, some code will duplicate */
    private void buildAddressFeature(StringBuilder sb, AddressFeature addressFeature) throws VCardBuildException {
        if (addressFeature != null) {
            try {
                boolean isQuotedPrintable = addressFeature.isQuotedPrintable();
                StringBuilder sb2 = new StringBuilder();
                if (addressFeature.hasGroup()) {
                    sb2.append(addressFeature.getGroup());
                    sb2.append(".");
                }
                sb2.append(addressFeature.getTypeString());
                if (addressFeature.hasCharset()) {
                    sb2.append(";CHARSET=");
                    sb2.append(addressFeature.getCharset().name());
                }
                if (addressFeature.hasLanguage()) {
                    sb2.append(";LANGUAGE=");
                    sb2.append(addressFeature.getLanguage().getLanguageCode());
                }
                if (isQuotedPrintable) {
                    sb2.append(";ENCODING=QUOTED-PRINTABLE");
                }
                if (addressFeature.hasAddressParameterTypes()) {
                    sb2.append(";");
                    Iterator<AddressParameterType> addressParameterTypes = addressFeature.getAddressParameterTypes();
                    switch (addressFeature.getParameterTypeStyle()) {
                        case PARAMETER_LIST:
                            while (addressParameterTypes.hasNext()) {
                                AddressParameterType next = addressParameterTypes.next();
                                sb2.append("TYPE=");
                                sb2.append(next.getType());
                                sb2.append(";");
                            }
                            break;
                        case PARAMETER_VALUE_LIST:
                            sb2.append("TYPE=");
                            while (addressParameterTypes.hasNext()) {
                                sb2.append(addressParameterTypes.next().getType());
                                sb2.append(",");
                            }
                            break;
                    }
                    sb2.deleteCharAt(sb2.length() - 1);
                }
                if (addressFeature.hasExtendedAddressParameterTypes()) {
                    Iterator<XAddressParameterType> extendedAddressParameterTypes = addressFeature.getExtendedAddressParameterTypes();
                    switch (addressFeature.getParameterTypeStyle()) {
                        case PARAMETER_LIST:
                            sb2.append(";");
                            while (extendedAddressParameterTypes.hasNext()) {
                                XAddressParameterType next2 = extendedAddressParameterTypes.next();
                                sb2.append("TYPE=");
                                sb2.append(next2.getXtendedTypeName());
                                if (next2.hasXtendedTypeValue()) {
                                    sb2.append(VCardUtils.LABEL_DELIMETER);
                                    sb2.append(next2.getXtendedTypeValue());
                                }
                                sb2.append(";");
                            }
                            break;
                        case PARAMETER_VALUE_LIST:
                            if (addressFeature.hasAddressParameterTypes()) {
                                sb2.append(",");
                            } else {
                                sb2.append(";TYPE=");
                            }
                            while (extendedAddressParameterTypes.hasNext()) {
                                XAddressParameterType next3 = extendedAddressParameterTypes.next();
                                sb2.append(next3.getXtendedTypeName());
                                if (next3.hasXtendedTypeValue()) {
                                    sb2.append(VCardUtils.LABEL_DELIMETER);
                                    sb2.append(next3.getXtendedTypeValue());
                                }
                                sb2.append(",");
                            }
                            break;
                    }
                    sb2.deleteCharAt(sb2.length() - 1);
                }
                if (addressFeature.hasExtendedParameters()) {
                    buildExtendParameters(addressFeature, sb2);
                }
                sb2.append(":");
                if (addressFeature.hasPostOfficebox()) {
                    sb2.append(escapeOrEncode(addressFeature.getPostOfficeBox(), isQuotedPrintable, addressFeature.getCharset()));
                }
                sb2.append(";");
                if (addressFeature.hasExtendedAddress()) {
                    sb2.append(escapeOrEncode(addressFeature.getExtendedAddress(), isQuotedPrintable, addressFeature.getCharset()));
                }
                sb2.append(";");
                if (addressFeature.hasStreetAddress()) {
                    sb2.append(escapeOrEncode(addressFeature.getStreetAddress(), isQuotedPrintable, addressFeature.getCharset()));
                }
                sb2.append(";");
                if (addressFeature.hasLocality()) {
                    sb2.append(escapeOrEncode(addressFeature.getLocality(), isQuotedPrintable, addressFeature.getCharset()));
                }
                sb2.append(";");
                if (addressFeature.hasRegion()) {
                    sb2.append(escapeOrEncode(addressFeature.getRegion(), isQuotedPrintable, addressFeature.getCharset()));
                }
                sb2.append(";");
                if (addressFeature.hasPostalCode()) {
                    sb2.append(escapeOrEncode(addressFeature.getPostalCode(), isQuotedPrintable, addressFeature.getCharset()));
                }
                sb2.append(";");
                if (addressFeature.hasCountryName()) {
                    sb2.append(escapeOrEncode(addressFeature.getCountryName(), isQuotedPrintable, addressFeature.getCharset()));
                }
                sb.append(VCardUtils.foldLine(sb2.toString(), this.eol, this.foldingScheme));
                sb.append(this.eol);
            } catch (Exception e) {
                throw new VCardBuildException("AddressFeature (" + VCardType.ADR.getType() + ") [" + e.getClass().getName() + "] " + e.getMessage(), e);
            }
        }
    }

    private void buildAgentFeature(StringBuilder sb, AgentFeature agentFeature) throws VCardBuildException {
        if (agentFeature != null) {
            try {
                if (!agentFeature.hasAgent()) {
                    throw new VCardBuildException("AgentFeature (" + VCardType.AGENT.getType() + ") exists but is empty.");
                }
                StringBuilder sb2 = new StringBuilder();
                if (agentFeature.hasGroup()) {
                    sb2.append(agentFeature.getGroup());
                    sb2.append(".");
                }
                sb2.append(agentFeature.getTypeString());
                if (agentFeature.hasCharset()) {
                    sb2.append(";CHARSET=");
                    sb2.append(agentFeature.getCharset().name());
                }
                if (agentFeature.isURI()) {
                    sb2.append(";");
                    sb2.append("VALUE=URI:");
                    sb2.append(agentFeature.getAgentURI().getPath());
                    return;
                }
                if (!agentFeature.isInline()) {
                    throw new VCardBuildException("AgentFeature (" + VCardType.AGENT.getType() + ") is not URI and not Inline, cannot proceed, must be one or the other.");
                }
                sb2.append(":");
                VCard agent = agentFeature.getAgent();
                if (agent instanceof VCardErrorHandling) {
                    ((VCardErrorHandling) agent).setThrowExceptions(true);
                }
                try {
                    try {
                        VCardWriter vCardWriter = new VCardWriter();
                        vCardWriter.setCompatibilityMode(this.compatMode);
                        vCardWriter.setFoldingScheme(this.foldingScheme);
                        vCardWriter.setOutputVersion(this.outputVersion);
                        vCardWriter.setVCard(agent);
                        sb2.append(VCardUtils.escapeString(vCardWriter.buildVCardString()));
                        sb.append(VCardUtils.foldLine(sb2.toString(), this.eol, this.foldingScheme));
                        sb.append(this.eol);
                    } catch (Exception e) {
                        throw new VCardBuildException(e.getMessage(), e);
                    }
                } catch (VCardException e2) {
                    throw new VCardBuildException(e2.getMessage(), e2);
                }
            } catch (Exception e3) {
                throw new VCardBuildException("AgentFeature (" + VCardType.AGENT.getType() + ") [" + e3.getClass().getName() + "] " + e3.getMessage(), e3);
            }
        }
    }

    private void buildBeginFeature(StringBuilder sb, BeginFeature beginFeature) throws VCardBuildException {
        try {
            if (beginFeature == null) {
                throw new VCardBuildException("Cannot continue because BeginFeature (" + VCardType.BEGIN.getType() + ") is null.");
            }
            if (beginFeature.hasGroup()) {
                sb.append(beginFeature.getGroup());
                sb.append(".");
            }
            sb.append(beginFeature.getTypeString());
            sb.append(":VCARD");
            sb.append(this.eol);
        } catch (Exception e) {
            throw new VCardBuildException("BeginFeature (" + VCardType.BEGIN.getType() + ") [" + e.getClass().getName() + "] " + e.getMessage(), e);
        }
    }

    private void buildBirthdayFeature(StringBuilder sb, BirthdayFeature birthdayFeature) throws VCardBuildException {
        if (birthdayFeature != null) {
            try {
                StringBuilder sb2 = new StringBuilder();
                if (birthdayFeature.hasGroup()) {
                    sb2.append(birthdayFeature.getGroup());
                    sb2.append(".");
                }
                sb2.append(birthdayFeature.getTypeString());
                if (birthdayFeature.hasCharset()) {
                    sb2.append(";CHARSET=");
                    sb2.append(birthdayFeature.getCharset().name());
                }
                if (birthdayFeature.hasBirthdayParameterType()) {
                    BirthdayParameterType birthdayParameterType = birthdayFeature.getBirthdayParameterType();
                    sb2.append(";VALUE=");
                    sb2.append(birthdayParameterType.getTypeName());
                }
                if (birthdayFeature.hasExtendedParameters()) {
                    buildExtendParameters(birthdayFeature, sb2);
                }
                ISOFormat iSO8601Format = birthdayFeature.getISO8601Format();
                sb2.append(":");
                sb2.append(ISOUtils.formatISO8601Date(birthdayFeature.getBirthday(), iSO8601Format));
                sb.append(VCardUtils.foldLine(sb2.toString(), this.eol, this.foldingScheme));
                sb.append(this.eol);
            } catch (Exception e) {
                throw new VCardBuildException("BirthdayFeature (" + VCardType.BDAY.getType() + ") [" + e.getClass().getName() + "] " + e.getMessage(), e);
            }
        }
    }

    private void buildCategoriesFeature(StringBuilder sb, CategoriesFeature categoriesFeature) throws VCardBuildException {
        if (categoriesFeature != null) {
            try {
                if (!categoriesFeature.hasCategories()) {
                    throw new VCardBuildException("CategoriesFeature (" + VCardType.CATEGORIES.getType() + ") exists but is empty.");
                }
                boolean isQuotedPrintable = categoriesFeature.isQuotedPrintable();
                StringBuilder sb2 = new StringBuilder();
                if (categoriesFeature.hasGroup()) {
                    sb2.append(categoriesFeature.getGroup());
                    sb2.append(".");
                }
                sb2.append(categoriesFeature.getTypeString());
                if (categoriesFeature.hasCharset()) {
                    sb2.append(";CHARSET=");
                    sb2.append(categoriesFeature.getCharset().name());
                }
                if (categoriesFeature.hasLanguage()) {
                    sb2.append(";LANGUAGE=");
                    sb2.append(categoriesFeature.getLanguage().getLanguageCode());
                }
                if (isQuotedPrintable) {
                    sb2.append(";ENCODING=QUOTED-PRINTABLE");
                }
                if (categoriesFeature.hasExtendedParameters()) {
                    buildExtendParameters(categoriesFeature, sb2);
                }
                sb2.append(":");
                Iterator<String> categories = categoriesFeature.getCategories();
                while (categories.hasNext()) {
                    sb2.append(escapeOrEncode(categories.next(), isQuotedPrintable, categoriesFeature.getCharset()));
                    switch (this.compatMode) {
                        case KDE_ADDRESS_BOOK:
                            sb2.append("\\,");
                            break;
                        default:
                            sb2.append(",");
                            break;
                    }
                }
                sb2.deleteCharAt(sb2.length() - 1);
                sb.append(VCardUtils.foldLine(sb2.toString(), this.eol, this.foldingScheme));
                sb.append(this.eol);
            } catch (Exception e) {
                throw new VCardBuildException("CategoriesFeature (" + VCardType.CATEGORIES.getType() + ") [" + e.getClass().getName() + "] " + e.getMessage(), e);
            }
        }
    }

    private void buildClassFeature(StringBuilder sb, ClassFeature classFeature) throws VCardBuildException {
        if (classFeature != null) {
            try {
                if (!classFeature.hasSecurityClass()) {
                    throw new VCardBuildException("ClassFeature (" + VCardType.CLASS.getType() + ") exists but is empty.");
                }
                boolean isQuotedPrintable = classFeature.isQuotedPrintable();
                StringBuilder sb2 = new StringBuilder();
                if (classFeature.hasGroup()) {
                    sb2.append(classFeature.getGroup());
                    sb2.append(".");
                }
                sb2.append(classFeature.getTypeString());
                if (classFeature.hasCharset()) {
                    sb2.append(";CHARSET=");
                    sb2.append(classFeature.getCharset().name());
                }
                if (classFeature.hasLanguage()) {
                    sb2.append(";LANGUAGE=");
                    sb2.append(classFeature.getLanguage().getLanguageCode());
                }
                if (isQuotedPrintable) {
                    sb2.append(";ENCODING=QUOTED-PRINTABLE");
                }
                if (classFeature.hasExtendedParameters()) {
                    buildExtendParameters(classFeature, sb2);
                }
                sb2.append(":");
                sb2.append(escapeOrEncode(classFeature.getSecurityClass(), isQuotedPrintable, classFeature.getCharset()));
                sb.append(VCardUtils.foldLine(sb2.toString(), this.eol, this.foldingScheme));
                sb.append(this.eol);
            } catch (Exception e) {
                throw new VCardBuildException("ClassFeature (" + VCardType.CLASS.getType() + ") [" + e.getClass().getName() + "] " + e.getMessage(), e);
            }
        }
    }

    private void buildDisplayableNameFeature(StringBuilder sb, DisplayableNameFeature displayableNameFeature) throws VCardBuildException {
        try {
            if (displayableNameFeature == null) {
                throw new VCardBuildException("DisplayableNameFeature (" + VCardType.NAME.getType() + ") cannot be left null.");
            }
            boolean isQuotedPrintable = displayableNameFeature.isQuotedPrintable();
            String name = displayableNameFeature.getName();
            StringBuilder sb2 = new StringBuilder();
            if (displayableNameFeature.hasGroup()) {
                sb2.append(displayableNameFeature.getGroup());
                sb2.append(".");
            }
            sb2.append(displayableNameFeature.getTypeString());
            if (displayableNameFeature.hasCharset()) {
                sb2.append(";CHARSET=");
                sb2.append(displayableNameFeature.getCharset().name());
            }
            if (displayableNameFeature.hasLanguage()) {
                sb2.append(";LANGUAGE=");
                sb2.append(displayableNameFeature.getLanguage().getLanguageCode());
            }
            if (isQuotedPrintable) {
                sb2.append(";ENCODING=QUOTED-PRINTABLE");
            }
            if (displayableNameFeature.hasExtendedParameters()) {
                buildExtendParameters(displayableNameFeature, sb2);
            }
            sb2.append(":");
            sb2.append(escapeOrEncode(name, isQuotedPrintable, displayableNameFeature.getCharset()));
            sb.append(VCardUtils.foldLine(sb2.toString(), this.eol, this.foldingScheme));
            sb.append(this.eol);
        } catch (Exception e) {
            throw new VCardBuildException("DisplayableNameFeature (" + VCardType.NAME.getType() + ") [" + e.getClass().getName() + "] " + e.getMessage(), e);
        }
    }

    /* JADX WARN: Can't fix incorrect switch cases order, some code will duplicate */
    private void buildEmailFeature(StringBuilder sb, EmailFeature emailFeature) throws VCardBuildException {
        if (emailFeature != null) {
            try {
                if (!emailFeature.hasEmail()) {
                    throw new VCardBuildException("EmailFeature (" + VCardType.EMAIL.getType() + ") exists but is empty.");
                }
                boolean isQuotedPrintable = emailFeature.isQuotedPrintable();
                StringBuilder sb2 = new StringBuilder();
                if (emailFeature.hasGroup()) {
                    sb2.append(emailFeature.getGroup());
                    sb2.append(".");
                }
                sb2.append(emailFeature.getTypeString());
                if (emailFeature.hasCharset()) {
                    sb2.append(";CHARSET=");
                    sb2.append(emailFeature.getCharset().name());
                }
                if (emailFeature.hasLanguage()) {
                    sb2.append(";LANGUAGE=");
                    sb2.append(emailFeature.getLanguage().getLanguageCode());
                }
                if (emailFeature.hasEmailParameterTypes()) {
                    sb2.append(";");
                    Iterator<EmailParameterType> emailParameterTypes = emailFeature.getEmailParameterTypes();
                    switch (emailFeature.getParameterTypeStyle()) {
                        case PARAMETER_LIST:
                            while (emailParameterTypes.hasNext()) {
                                EmailParameterType next = emailParameterTypes.next();
                                sb2.append("TYPE=");
                                sb2.append(next.getType());
                                sb2.append(";");
                            }
                            break;
                        case PARAMETER_VALUE_LIST:
                            sb2.append("TYPE=");
                            while (emailParameterTypes.hasNext()) {
                                sb2.append(emailParameterTypes.next().getType());
                                sb2.append(",");
                            }
                            break;
                    }
                    sb2.deleteCharAt(sb2.length() - 1);
                }
                if (emailFeature.hasExtendedEmailParameterTypes()) {
                    Iterator<XEmailParameterType> extendedEmailParameterTypes = emailFeature.getExtendedEmailParameterTypes();
                    switch (emailFeature.getParameterTypeStyle()) {
                        case PARAMETER_LIST:
                            sb2.append(";");
                            while (extendedEmailParameterTypes.hasNext()) {
                                XEmailParameterType next2 = extendedEmailParameterTypes.next();
                                sb2.append("TYPE=");
                                sb2.append(next2.getXtendedTypeName());
                                if (next2.hasXtendedTypeValue()) {
                                    sb2.append(VCardUtils.LABEL_DELIMETER);
                                    sb2.append(next2.getXtendedTypeValue());
                                }
                                sb2.append(";");
                            }
                            break;
                        case PARAMETER_VALUE_LIST:
                            if (emailFeature.hasEmailParameterTypes()) {
                                sb2.append(",");
                            } else {
                                sb2.append(";TYPE=");
                            }
                            while (extendedEmailParameterTypes.hasNext()) {
                                XEmailParameterType next3 = extendedEmailParameterTypes.next();
                                sb2.append(next3.getXtendedTypeName());
                                if (next3.hasXtendedTypeValue()) {
                                    sb2.append(VCardUtils.LABEL_DELIMETER);
                                    sb2.append(next3.getXtendedTypeValue());
                                }
                                sb2.append(",");
                            }
                            break;
                    }
                    sb2.deleteCharAt(sb2.length() - 1);
                }
                EncodingType encodingType = emailFeature.getEncodingType();
                switch (encodingType) {
                    case BASE64:
                    case BINARY:
                        sb2.append(";ENCODING=");
                        sb2.append(encodingType.getType());
                        sb2.append(":");
                        byte[] bytes = emailFeature.hasCharset() ? emailFeature.getEmail().getBytes(emailFeature.getCharset().name()) : emailFeature.getEmail().getBytes(Charset.defaultCharset().name());
                        if (!emailFeature.isSetCompression()) {
                            sb2.append(Base64Wrapper.encode(bytes));
                            break;
                        } else {
                            sb2.append(Base64Wrapper.encode(bytes, Base64Wrapper.OPTIONS.GZIP_COMPRESSION));
                            break;
                        }
                    case QUOTED_PRINTABLE:
                        sb2.append(";ENCODING=QUOTED-PRINTABLE");
                    default:
                        sb2.append(":");
                        sb2.append(escapeOrEncode(emailFeature.getEmail(), isQuotedPrintable, emailFeature.getCharset()));
                        break;
                }
                sb.append(VCardUtils.foldLine(sb2.toString(), this.eol, this.binaryFoldingScheme));
                sb.append(this.eol);
            } catch (Exception e) {
                throw new VCardBuildException("EmailFeature (" + VCardType.EMAIL.getType() + ") [" + e.getClass().getName() + "] " + e.getMessage(), e);
            }
        }
    }

    private void buildEndFeature(StringBuilder sb, EndFeature endFeature) throws VCardBuildException {
        try {
            if (endFeature == null) {
                throw new VCardBuildException("Cannot continue because EndFeature (" + VCardType.END.getType() + ") is null.");
            }
            if (endFeature.hasGroup()) {
                sb.append(endFeature.getGroup());
                sb.append(".");
            }
            sb.append(endFeature.getTypeString());
            sb.append(":VCARD");
            sb.append(this.eol);
        } catch (Exception e) {
            throw new VCardBuildException("EndFeature (" + VCardType.END.getType() + ") [" + e.getClass().getName() + "] " + e.getMessage(), e);
        }
    }

    private void buildExtendParameters(TypeTools typeTools, StringBuilder sb) {
        Iterator<ExtendedParameterType> extendedParameters = typeTools.getExtendedParameters();
        switch (typeTools.getParameterTypeStyle()) {
            case PARAMETER_LIST:
                sb.append(";");
                while (extendedParameters.hasNext()) {
                    ExtendedParameterType next = extendedParameters.next();
                    sb.append(next.getXtendedTypeName());
                    if (next.hasXtendedTypeValue()) {
                        sb.append(VCardUtils.LABEL_DELIMETER);
                        sb.append(next.getXtendedTypeValue());
                    }
                    sb.append(";");
                }
                break;
            case PARAMETER_VALUE_LIST:
                if (typeTools.hasExtendedParameters()) {
                    sb.append(",");
                } else {
                    sb.append(";");
                }
                while (extendedParameters.hasNext()) {
                    ExtendedParameterType next2 = extendedParameters.next();
                    sb.append(next2.getXtendedTypeName());
                    if (next2.hasXtendedTypeValue()) {
                        sb.append(VCardUtils.LABEL_DELIMETER);
                        sb.append(next2.getXtendedTypeValue());
                    }
                    sb.append(",");
                }
                break;
        }
        sb.deleteCharAt(sb.length() - 1);
    }

    private void buildExtendedFeature(StringBuilder sb, ExtendedFeature extendedFeature) throws VCardBuildException {
        if (extendedFeature != null) {
            try {
                if (!extendedFeature.hasExtension()) {
                    throw new VCardBuildException("ExtendedFeature (" + extendedFeature.getExtensionName() + ") exists but is empty.");
                }
                boolean isQuotedPrintable = extendedFeature.isQuotedPrintable();
                StringBuilder sb2 = new StringBuilder();
                if (extendedFeature.hasGroup()) {
                    sb2.append(extendedFeature.getGroup());
                    sb2.append(".");
                }
                sb2.append(extendedFeature.getExtensionName());
                if (extendedFeature.hasCharset()) {
                    sb2.append(";CHARSET=");
                    sb2.append(extendedFeature.getCharset().name());
                }
                if (extendedFeature.hasLanguage()) {
                    sb2.append(";LANGUAGE=");
                    sb2.append(extendedFeature.getLanguage().getLanguageCode());
                }
                if (isQuotedPrintable) {
                    sb2.append(";ENCODING=QUOTED-PRINTABLE");
                }
                if (extendedFeature.hasExtendedParameters()) {
                    buildExtendParameters(extendedFeature, sb2);
                }
                sb2.append(":");
                sb2.append(escapeOrEncode(extendedFeature.getExtensionData(), isQuotedPrintable, extendedFeature.getCharset()));
                sb.append(VCardUtils.foldLine(sb2.toString(), this.eol, this.foldingScheme));
                sb.append(this.eol);
            } catch (Exception e) {
                throw new VCardBuildException("ExtendedFeature (" + VCardType.XTENDED.getType() + ") [" + e.getClass().getName() + "] " + e.getMessage(), e);
            }
        }
    }

    private void buildFormattedNameFeature(StringBuilder sb, FormattedNameFeature formattedNameFeature) throws VCardBuildException {
        try {
            if (formattedNameFeature == null) {
                throw new VCardBuildException("FormattedNameFeature (" + VCardType.FN.getType() + ") cannot be left null.");
            }
            boolean isQuotedPrintable = formattedNameFeature.isQuotedPrintable();
            String formattedName = formattedNameFeature.getFormattedName();
            StringBuilder sb2 = new StringBuilder();
            if (formattedNameFeature.hasGroup()) {
                sb2.append(formattedNameFeature.getGroup());
                sb2.append(".");
            }
            sb2.append(formattedNameFeature.getTypeString());
            if (formattedNameFeature.hasCharset()) {
                sb2.append(";CHARSET=");
                sb2.append(formattedNameFeature.getCharset().name());
            }
            if (formattedNameFeature.hasLanguage()) {
                sb2.append(";LANGUAGE=");
                sb2.append(formattedNameFeature.getLanguage().getLanguageCode());
            }
            if (isQuotedPrintable) {
                sb2.append(";ENCODING=QUOTED-PRINTABLE");
            }
            if (formattedNameFeature.hasExtendedParameters()) {
                buildExtendParameters(formattedNameFeature, sb2);
            }
            sb2.append(":");
            sb2.append(escapeOrEncode(formattedName, isQuotedPrintable, formattedNameFeature.getCharset()));
            sb.append(VCardUtils.foldLine(sb2.toString(), this.eol, this.foldingScheme));
            sb.append(this.eol);
        } catch (Exception e) {
            throw new VCardBuildException("FormattedNameFeature (" + VCardType.FN.getType() + ") [" + e.getClass().getName() + "] " + e.getMessage(), e);
        }
    }

    private void buildGeographicPositionFeature(StringBuilder sb, GeographicPositionFeature geographicPositionFeature) throws VCardBuildException {
        if (geographicPositionFeature != null) {
            try {
                StringBuilder sb2 = new StringBuilder();
                if (geographicPositionFeature.hasGroup()) {
                    sb2.append(geographicPositionFeature.getGroup());
                    sb2.append(".");
                }
                sb2.append(geographicPositionFeature.getTypeString());
                if (geographicPositionFeature.hasCharset()) {
                    sb2.append(";CHARSET=");
                    sb2.append(geographicPositionFeature.getCharset().name());
                }
                if (geographicPositionFeature.hasExtendedParameters()) {
                    buildExtendParameters(geographicPositionFeature, sb2);
                }
                sb2.append(":");
                sb2.append(VCardUtils.getGeographicPositionFormatter().format(geographicPositionFeature.getLatitude()));
                sb2.append(";");
                sb2.append(VCardUtils.getGeographicPositionFormatter().format(geographicPositionFeature.getLongitude()));
                sb.append(VCardUtils.foldLine(sb2.toString(), this.eol, this.foldingScheme));
                sb.append(this.eol);
            } catch (Exception e) {
                throw new VCardBuildException("GeographicPositionFeature (" + VCardType.GEO.getType() + ") [" + e.getClass().getName() + "] " + e.getMessage(), e);
            }
        }
    }

    /* JADX WARN: Can't fix incorrect switch cases order, some code will duplicate */
    private void buildImppFeature(StringBuilder sb, IMPPFeature iMPPFeature) throws VCardBuildException {
        if (iMPPFeature != null) {
            try {
                if (!iMPPFeature.hasURI()) {
                    throw new VCardBuildException("IMPPFeature (" + VCardType.IMPP.getType() + ") exists but is empty.");
                }
                String uri = iMPPFeature.getURI().toString();
                StringBuilder sb2 = new StringBuilder();
                if (iMPPFeature.hasGroup()) {
                    sb2.append(iMPPFeature.getGroup());
                    sb2.append(".");
                }
                sb2.append(iMPPFeature.getTypeString());
                if (iMPPFeature.hasIMPPParameterTypes()) {
                    sb2.append(";");
                    Iterator<IMPPParameterType> iMPPParameterTypes = iMPPFeature.getIMPPParameterTypes();
                    switch (iMPPFeature.getParameterTypeStyle()) {
                        case PARAMETER_LIST:
                            while (iMPPParameterTypes.hasNext()) {
                                IMPPParameterType next = iMPPParameterTypes.next();
                                sb2.append("TYPE=");
                                sb2.append(next.getType());
                                sb2.append(";");
                            }
                            break;
                        case PARAMETER_VALUE_LIST:
                            sb2.append("TYPE=");
                            while (iMPPParameterTypes.hasNext()) {
                                sb2.append(iMPPParameterTypes.next().getType());
                                sb2.append(",");
                            }
                            break;
                    }
                    sb2.deleteCharAt(sb2.length() - 1);
                }
                if (iMPPFeature.hasExtendedIMPPParameterTypes()) {
                    Iterator<XIMPPParameterType> extendedIMPPParameterTypes = iMPPFeature.getExtendedIMPPParameterTypes();
                    switch (iMPPFeature.getParameterTypeStyle()) {
                        case PARAMETER_LIST:
                            sb2.append(";");
                            while (extendedIMPPParameterTypes.hasNext()) {
                                XIMPPParameterType next2 = extendedIMPPParameterTypes.next();
                                sb2.append("TYPE=");
                                sb2.append(next2.getXtendedTypeName());
                                if (next2.hasXtendedTypeValue()) {
                                    sb2.append(VCardUtils.LABEL_DELIMETER);
                                    sb2.append(next2.getXtendedTypeValue());
                                }
                                sb2.append(";");
                            }
                            break;
                        case PARAMETER_VALUE_LIST:
                            if (iMPPFeature.hasIMPPParameterTypes()) {
                                sb2.append(",");
                            } else {
                                sb2.append(";TYPE=");
                            }
                            while (extendedIMPPParameterTypes.hasNext()) {
                                XIMPPParameterType next3 = extendedIMPPParameterTypes.next();
                                sb2.append(next3.getXtendedTypeName());
                                if (next3.hasXtendedTypeValue()) {
                                    sb2.append(VCardUtils.LABEL_DELIMETER);
                                    sb2.append(next3.getXtendedTypeValue());
                                }
                                sb2.append(",");
                            }
                            break;
                    }
                    sb2.deleteCharAt(sb2.length() - 1);
                }
                if (iMPPFeature.hasExtendedParameters()) {
                    buildExtendParameters(iMPPFeature, sb2);
                }
                sb2.append(":");
                sb2.append(uri);
                sb.append(VCardUtils.foldLine(sb2.toString(), this.eol, this.foldingScheme));
                sb.append(this.eol);
            } catch (Exception e) {
                throw new VCardBuildException("IMPPFeature (" + VCardType.IMPP.getType() + ") [" + e.getClass().getName() + "] " + e.getMessage(), e);
            }
        }
    }

    /* JADX WARN: Can't fix incorrect switch cases order, some code will duplicate */
    /* JADX WARN: Removed duplicated region for block: B:34:0x01af A[Catch: Exception -> 0x00bf, TryCatch #0 {Exception -> 0x00bf, blocks: (B:5:0x0002, B:7:0x0008, B:9:0x0013, B:10:0x001f, B:12:0x002c, B:13:0x0041, B:15:0x0049, B:19:0x0054, B:20:0x0063, B:21:0x00b0, B:22:0x00ff, B:23:0x010a, B:24:0x0066, B:26:0x006c, B:27:0x0081, B:29:0x0087, B:30:0x008a, B:31:0x009a, B:32:0x009d, B:33:0x00aa, B:34:0x01af, B:36:0x01bb, B:39:0x011c, B:42:0x012f, B:41:0x0168, B:51:0x015e, B:52:0x0167, B:53:0x016e, B:56:0x0183, B:55:0x01a6, B:65:0x019c, B:66:0x01a5, B:68:0x01c2, B:69:0x01e6, B:44:0x0123, B:46:0x0129, B:49:0x0156, B:58:0x0174, B:60:0x017a, B:63:0x0191), top: B:4:0x0002, inners: #1, #2 }] */
    /* JADX WARN: Removed duplicated region for block: B:36:0x01bb A[Catch: Exception -> 0x00bf, TryCatch #0 {Exception -> 0x00bf, blocks: (B:5:0x0002, B:7:0x0008, B:9:0x0013, B:10:0x001f, B:12:0x002c, B:13:0x0041, B:15:0x0049, B:19:0x0054, B:20:0x0063, B:21:0x00b0, B:22:0x00ff, B:23:0x010a, B:24:0x0066, B:26:0x006c, B:27:0x0081, B:29:0x0087, B:30:0x008a, B:31:0x009a, B:32:0x009d, B:33:0x00aa, B:34:0x01af, B:36:0x01bb, B:39:0x011c, B:42:0x012f, B:41:0x0168, B:51:0x015e, B:52:0x0167, B:53:0x016e, B:56:0x0183, B:55:0x01a6, B:65:0x019c, B:66:0x01a5, B:68:0x01c2, B:69:0x01e6, B:44:0x0123, B:46:0x0129, B:49:0x0156, B:58:0x0174, B:60:0x017a, B:63:0x0191), top: B:4:0x0002, inners: #1, #2 }] */
    /* JADX WARN: Removed duplicated region for block: B:38:? A[RETURN, SYNTHETIC] */
    /*
        Code decompiled incorrectly, please refer to instructions dump.
        To view partially-correct add '--show-bad-code' argument
    */
    private void buildKeyFeature(java.lang.StringBuilder r12, net.sourceforge.cardme.vcard.features.KeyFeature r13) throws net.sourceforge.cardme.vcard.errors.VCardBuildException {
        /*
            Method dump skipped, instructions count: 548
            To view this dump add '--comments-level debug' option
        */
        throw new UnsupportedOperationException("Method not decompiled: net.sourceforge.cardme.io.VCardWriter.buildKeyFeature(java.lang.StringBuilder, net.sourceforge.cardme.vcard.features.KeyFeature):void");
    }

    /* JADX WARN: Can't fix incorrect switch cases order, some code will duplicate */
    private void buildLabelFeature(StringBuilder sb, LabelFeature labelFeature) throws VCardBuildException {
        if (labelFeature != null) {
            try {
                if (!labelFeature.hasLabel()) {
                    throw new VCardBuildException("LabelFeature (" + VCardType.LABEL.getType() + ") exists but is empty.");
                }
                boolean isQuotedPrintable = labelFeature.isQuotedPrintable();
                StringBuilder sb2 = new StringBuilder();
                if (labelFeature.hasGroup()) {
                    sb2.append(labelFeature.getGroup());
                    sb2.append(".");
                }
                sb2.append(labelFeature.getTypeString());
                if (labelFeature.hasCharset()) {
                    sb2.append(";CHARSET=");
                    sb2.append(labelFeature.getCharset().name());
                }
                if (labelFeature.hasLanguage()) {
                    sb2.append(";LANGUAGE=");
                    sb2.append(labelFeature.getLanguage().getLanguageCode());
                }
                if (isQuotedPrintable) {
                    sb2.append(";ENCODING=QUOTED-PRINTABLE");
                }
                if (labelFeature.hasLabelParameterTypes()) {
                    sb2.append(";");
                    Iterator<LabelParameterType> labelParameterTypes = labelFeature.getLabelParameterTypes();
                    switch (labelFeature.getParameterTypeStyle()) {
                        case PARAMETER_LIST:
                            while (labelParameterTypes.hasNext()) {
                                LabelParameterType next = labelParameterTypes.next();
                                sb2.append("TYPE=");
                                sb2.append(next.getType());
                                sb2.append(";");
                            }
                            break;
                        case PARAMETER_VALUE_LIST:
                            sb2.append("TYPE=");
                            while (labelParameterTypes.hasNext()) {
                                sb2.append(labelParameterTypes.next().getType());
                                sb2.append(",");
                            }
                            break;
                    }
                    sb2.deleteCharAt(sb2.length() - 1);
                }
                if (labelFeature.hasExtendedLabelParameterTypes()) {
                    Iterator<XLabelParameterType> extendedLabelParameterTypes = labelFeature.getExtendedLabelParameterTypes();
                    switch (labelFeature.getParameterTypeStyle()) {
                        case PARAMETER_LIST:
                            sb2.append(";");
                            while (extendedLabelParameterTypes.hasNext()) {
                                XLabelParameterType next2 = extendedLabelParameterTypes.next();
                                sb2.append("TYPE=");
                                sb2.append(next2.getXtendedTypeName());
                                if (next2.hasXtendedTypeValue()) {
                                    sb2.append(VCardUtils.LABEL_DELIMETER);
                                    sb2.append(next2.getXtendedTypeValue());
                                }
                                sb2.append(";");
                            }
                            break;
                        case PARAMETER_VALUE_LIST:
                            if (labelFeature.hasLabelParameterTypes()) {
                                sb2.append(",");
                            } else {
                                sb2.append(";TYPE=");
                            }
                            while (extendedLabelParameterTypes.hasNext()) {
                                XLabelParameterType next3 = extendedLabelParameterTypes.next();
                                sb2.append(next3.getXtendedTypeName());
                                if (next3.hasXtendedTypeValue()) {
                                    sb2.append(VCardUtils.LABEL_DELIMETER);
                                    sb2.append(next3.getXtendedTypeValue());
                                }
                                sb2.append(",");
                            }
                            break;
                    }
                    sb2.deleteCharAt(sb2.length() - 1);
                }
                if (labelFeature.hasExtendedParameters()) {
                    buildExtendParameters(labelFeature, sb2);
                }
                sb2.append(":");
                sb2.append(escapeOrEncode(labelFeature.getLabel(), isQuotedPrintable, labelFeature.getCharset()));
                String sb3 = sb2.toString();
                sb.append(isQuotedPrintable ? VCardUtils.foldLine(sb3, "=0D=0A=\r\n", this.foldingScheme) : VCardUtils.foldLine(sb3, this.foldingScheme));
                sb.append(this.eol);
            } catch (Exception e) {
                throw new VCardBuildException("LablelFeature (" + VCardType.LABEL.getType() + ") [" + e.getClass().getName() + "] " + e.getMessage(), e);
            }
        }
    }

    /* JADX WARN: Can't fix incorrect switch cases order, some code will duplicate */
    private void buildLogoFeature(StringBuilder sb, LogoFeature logoFeature) throws VCardBuildException {
        if (logoFeature != null) {
            try {
                if (!logoFeature.hasLogo()) {
                    throw new VCardBuildException("LogoFeature (" + VCardType.LOGO.getType() + ") exists but is empty.");
                }
                StringBuilder sb2 = new StringBuilder();
                if (logoFeature.hasGroup()) {
                    sb2.append(logoFeature.getGroup());
                    sb2.append(".");
                }
                sb2.append(logoFeature.getTypeString());
                sb2.append(";");
                String str = null;
                if (logoFeature.hasCharset()) {
                    sb2.append("CHARSET=");
                    sb2.append(logoFeature.getCharset().name());
                    sb2.append(";");
                }
                if (logoFeature.isURI()) {
                    sb2.append("VALUE=URI:");
                    sb2.append(logoFeature.getLogoURI().toString());
                    str = VCardUtils.foldLine(sb2.toString(), this.eol, this.foldingScheme);
                } else {
                    if (!logoFeature.isInline()) {
                        throw new VCardBuildException("LogoFeature (" + VCardType.LOGO.getType() + ") is not URI and not Inline, cannot proceed, must be one or the other.");
                    }
                    switch (this.compatMode) {
                        case MS_OUTLOOK:
                            sb2.append("ENCODING=");
                            sb2.append(EncodingType.BASE64.getType());
                            break;
                        case I_PHONE:
                        case KDE_ADDRESS_BOOK:
                        case EVOLUTION:
                        case RFC2426:
                            sb2.append("ENCODING=");
                            sb2.append(logoFeature.getEncodingType().getType());
                            break;
                        case MAC_ADDRESS_BOOK:
                            sb2.append(EncodingType.BASE64.getType());
                            break;
                    }
                    if (logoFeature.hasImageMediaType()) {
                        sb2.append(";");
                        sb2.append("TYPE=");
                        sb2.append(logoFeature.getImageMediaType().getTypeName());
                    }
                    if (logoFeature.hasExtendedParameters()) {
                        buildExtendParameters(logoFeature, sb2);
                    }
                    sb2.append(":");
                    switch (this.compatMode) {
                        case MS_OUTLOOK:
                        case MAC_ADDRESS_BOOK:
                            try {
                                byte[] logo = logoFeature.getLogo();
                                String encode = logoFeature.isSetCompression() ? Base64Wrapper.encode(logo, Base64Wrapper.OPTIONS.GZIP_COMPRESSION) : Base64Wrapper.encode(logo, Base64Wrapper.OPTIONS.NO_COMPRESSION);
                                String foldLine = VCardUtils.foldLine(sb2.toString(), this.eol, this.binaryFoldingScheme);
                                str = VCardUtils.foldLine(encode, this.binaryFoldingScheme);
                                sb.append(foldLine);
                                sb.append(this.eol);
                                sb.append(this.binaryFoldingScheme.getIndent());
                                break;
                            } catch (Exception e) {
                                throw new VCardBuildException(e.getMessage(), e);
                            }
                        case I_PHONE:
                        case KDE_ADDRESS_BOOK:
                        case EVOLUTION:
                        case RFC2426:
                            try {
                                byte[] logo2 = logoFeature.getLogo();
                                if (logoFeature.isSetCompression()) {
                                    sb2.append(Base64Wrapper.encode(logo2, Base64Wrapper.OPTIONS.GZIP_COMPRESSION));
                                } else {
                                    sb2.append(Base64Wrapper.encode(logo2, Base64Wrapper.OPTIONS.NO_COMPRESSION));
                                }
                                str = VCardUtils.foldLine(sb2.toString(), this.eol, this.binaryFoldingScheme);
                                break;
                            } catch (Exception e2) {
                                throw new VCardBuildException(e2.getMessage(), e2);
                            }
                    }
                }
                sb.append(str);
                switch (this.compatMode) {
                    case MS_OUTLOOK:
                        sb.append(this.eol);
                        sb.append(this.eol);
                        return;
                    case I_PHONE:
                    case MAC_ADDRESS_BOOK:
                    case KDE_ADDRESS_BOOK:
                    case EVOLUTION:
                    case RFC2426:
                        sb.append(this.eol);
                        return;
                    case GMAIL:
                    case IOS_EXPORTER:
                    default:
                        return;
                }
            } catch (Exception e3) {
                throw new VCardBuildException("LogoFeature (" + VCardType.LOGO.getType() + ") [" + e3.getClass().getName() + "] " + e3.getMessage(), e3);
            }
        }
    }

    private void buildMailerFeature(StringBuilder sb, MailerFeature mailerFeature) throws VCardBuildException {
        if (mailerFeature != null) {
            try {
                if (!mailerFeature.hasMailer()) {
                    throw new VCardBuildException("MailerFeature (" + VCardType.MAILER.getType() + ") exists but is empty.");
                }
                boolean isQuotedPrintable = mailerFeature.isQuotedPrintable();
                String mailer = mailerFeature.getMailer();
                StringBuilder sb2 = new StringBuilder();
                if (mailerFeature.hasGroup()) {
                    sb2.append(mailerFeature.getGroup());
                    sb2.append(".");
                }
                sb2.append(mailerFeature.getTypeString());
                if (mailerFeature.hasCharset()) {
                    sb2.append(";CHARSET=");
                    sb2.append(mailerFeature.getCharset().name());
                }
                if (mailerFeature.hasLanguage()) {
                    sb2.append(";LANGUAGE=");
                    sb2.append(mailerFeature.getLanguage().getLanguageCode());
                }
                if (isQuotedPrintable) {
                    sb2.append(";ENCODING=QUOTED-PRINTABLE");
                }
                if (mailerFeature.hasExtendedParameters()) {
                    buildExtendParameters(mailerFeature, sb2);
                }
                sb2.append(":");
                sb2.append(escapeOrEncode(mailer, isQuotedPrintable, mailerFeature.getCharset()));
                sb.append(VCardUtils.foldLine(sb2.toString(), this.eol, this.foldingScheme));
                sb.append(this.eol);
            } catch (Exception e) {
                throw new VCardBuildException("MailerFeature (" + VCardType.MAILER.getType() + ") [" + e.getClass().getName() + "] " + e.getMessage(), e);
            }
        }
    }

    private void buildNameFeature(StringBuilder sb, NameFeature nameFeature) throws VCardBuildException {
        try {
            if (nameFeature == null) {
                throw new VCardBuildException("NameFeature (" + VCardType.N.getType() + ") cannot be left null.");
            }
            boolean isQuotedPrintable = nameFeature.isQuotedPrintable();
            StringBuilder sb2 = new StringBuilder();
            if (nameFeature.hasGroup()) {
                sb2.append(nameFeature.getGroup());
                sb2.append(".");
            }
            sb2.append(nameFeature.getTypeString());
            if (nameFeature.hasCharset()) {
                sb2.append(";CHARSET=");
                sb2.append(nameFeature.getCharset().name());
            }
            if (nameFeature.hasLanguage()) {
                sb2.append(";LANGUAGE=");
                sb2.append(nameFeature.getLanguage().getLanguageCode());
            }
            if (isQuotedPrintable) {
                sb2.append(";ENCODING=QUOTED-PRINTABLE");
            }
            if (nameFeature.hasExtendedParameters()) {
                buildExtendParameters(nameFeature, sb2);
            }
            sb2.append(":");
            if (nameFeature.hasFamilyName()) {
                sb2.append(escapeOrEncode(nameFeature.getFamilyName(), isQuotedPrintable, nameFeature.getCharset()));
            }
            sb2.append(";");
            if (nameFeature.hasGivenName()) {
                sb2.append(escapeOrEncode(nameFeature.getGivenName(), isQuotedPrintable, nameFeature.getCharset()));
            }
            sb2.append(";");
            if (nameFeature.hasAdditionalNames()) {
                Iterator<String> additionalNames = nameFeature.getAdditionalNames();
                while (additionalNames.hasNext()) {
                    sb2.append(escapeOrEncode(additionalNames.next(), isQuotedPrintable, nameFeature.getCharset()));
                    sb2.append(",");
                }
                sb2.deleteCharAt(sb2.length() - 1);
            }
            sb2.append(";");
            if (nameFeature.hasHonorificPrefixes()) {
                Iterator<String> honorificPrefixes = nameFeature.getHonorificPrefixes();
                while (honorificPrefixes.hasNext()) {
                    sb2.append(escapeOrEncode(honorificPrefixes.next(), isQuotedPrintable, nameFeature.getCharset()));
                    sb2.append(",");
                }
                sb2.deleteCharAt(sb2.length() - 1);
            }
            sb2.append(";");
            if (nameFeature.hasHonorificSuffixes()) {
                Iterator<String> honorificSuffixes = nameFeature.getHonorificSuffixes();
                while (honorificSuffixes.hasNext()) {
                    sb2.append(escapeOrEncode(honorificSuffixes.next(), isQuotedPrintable, nameFeature.getCharset()));
                    sb2.append(",");
                }
                sb2.deleteCharAt(sb2.length() - 1);
            }
            sb.append(VCardUtils.foldLine(sb2.toString(), this.eol, this.foldingScheme));
            sb.append(this.eol);
        } catch (Exception e) {
            throw new VCardBuildException("NameFeature (" + VCardType.N.getType() + ") [" + e.getClass().getName() + "] " + e.getMessage(), e);
        }
    }

    private void buildNicknames(StringBuilder sb, NicknameFeature nicknameFeature) throws VCardBuildException {
        if (nicknameFeature != null) {
            try {
                if (!nicknameFeature.hasNicknames()) {
                    throw new VCardBuildException("NicknameFeature (" + VCardType.NICKNAME.getType() + ") exists but is empty.");
                }
                boolean isQuotedPrintable = nicknameFeature.isQuotedPrintable();
                StringBuilder sb2 = new StringBuilder();
                if (nicknameFeature.hasGroup()) {
                    sb2.append(nicknameFeature.getGroup());
                    sb2.append(".");
                }
                sb2.append(nicknameFeature.getTypeString());
                if (nicknameFeature.hasCharset()) {
                    sb2.append(";CHARSET=");
                    sb2.append(nicknameFeature.getCharset().name());
                }
                if (nicknameFeature.hasLanguage()) {
                    sb2.append(";LANGUAGE=");
                    sb2.append(nicknameFeature.getLanguage().getLanguageCode());
                }
                if (isQuotedPrintable) {
                    sb2.append(";ENCODING=QUOTED-PRINTABLE");
                }
                if (nicknameFeature.hasExtendedParameters()) {
                    buildExtendParameters(nicknameFeature, sb2);
                }
                sb2.append(":");
                Iterator<String> nicknames = nicknameFeature.getNicknames();
                while (nicknames.hasNext()) {
                    sb2.append(escapeOrEncode(nicknames.next(), isQuotedPrintable, nicknameFeature.getCharset()));
                    sb2.append(",");
                }
                sb2.deleteCharAt(sb2.length() - 1);
                sb.append(VCardUtils.foldLine(sb2.toString(), this.eol, this.foldingScheme));
                sb.append(this.eol);
            } catch (Exception e) {
                throw new VCardBuildException("NicknameFeature (" + VCardType.NICKNAME.getType() + ") [" + e.getClass().getName() + "] " + e.getMessage(), e);
            }
        }
    }

    private void buildNoteFeature(StringBuilder sb, NoteFeature noteFeature) throws VCardBuildException {
        if (noteFeature != null) {
            try {
                if (!noteFeature.hasNote()) {
                    throw new VCardBuildException("NoteFeature (" + VCardType.NOTE.getType() + ") exists but is empty.");
                }
                boolean isQuotedPrintable = noteFeature.isQuotedPrintable();
                StringBuilder sb2 = new StringBuilder();
                if (noteFeature.hasGroup()) {
                    sb2.append(noteFeature.getGroup());
                    sb2.append(".");
                }
                sb2.append(noteFeature.getTypeString());
                if (noteFeature.hasCharset()) {
                    sb2.append(";CHARSET=");
                    sb2.append(noteFeature.getCharset().name());
                }
                if (noteFeature.hasLanguage()) {
                    sb2.append(";LANGUAGE=");
                    sb2.append(noteFeature.getLanguage().getLanguageCode());
                }
                if (isQuotedPrintable) {
                    sb2.append(";ENCODING=QUOTED-PRINTABLE");
                }
                if (noteFeature.hasExtendedParameters()) {
                    buildExtendParameters(noteFeature, sb2);
                }
                sb2.append(":");
                sb2.append(escapeOrEncode(noteFeature.getNote(), isQuotedPrintable, noteFeature.getCharset()));
                sb.append(VCardUtils.foldLine(sb2.toString(), this.eol, this.foldingScheme));
                sb.append(this.eol);
            } catch (Exception e) {
                throw new VCardBuildException("NoteFeature (" + VCardType.NOTE.getType() + ") [" + e.getClass().getName() + "] " + e.getMessage(), e);
            }
        }
    }

    private void buildOrganization(StringBuilder sb, OrganizationFeature organizationFeature) throws VCardBuildException {
        if (organizationFeature != null) {
            try {
                if (!organizationFeature.hasOrganizations()) {
                    throw new VCardBuildException("OrganizationFeature (" + VCardType.ORG.getType() + ") exists but is empty.");
                }
                boolean isQuotedPrintable = organizationFeature.isQuotedPrintable();
                StringBuilder sb2 = new StringBuilder();
                if (organizationFeature.hasGroup()) {
                    sb2.append(organizationFeature.getGroup());
                    sb2.append(".");
                }
                sb2.append(organizationFeature.getTypeString());
                if (organizationFeature.hasCharset()) {
                    sb2.append(";CHARSET=");
                    sb2.append(organizationFeature.getCharset().name());
                }
                if (organizationFeature.hasLanguage()) {
                    sb2.append(";LANGUAGE=");
                    sb2.append(organizationFeature.getLanguage().getLanguageCode());
                }
                if (isQuotedPrintable) {
                    sb2.append(";ENCODING=QUOTED-PRINTABLE");
                }
                if (organizationFeature.hasExtendedParameters()) {
                    buildExtendParameters(organizationFeature, sb2);
                }
                sb2.append(":");
                Iterator<String> organizations = organizationFeature.getOrganizations();
                while (organizations.hasNext()) {
                    sb2.append(escapeOrEncode(organizations.next(), isQuotedPrintable, organizationFeature.getCharset()));
                    sb2.append(";");
                }
                sb2.deleteCharAt(sb2.length() - 1);
                sb.append(VCardUtils.foldLine(sb2.toString(), this.eol, this.foldingScheme));
                sb.append(this.eol);
            } catch (Exception e) {
                throw new VCardBuildException("OrganizationFeature (" + VCardType.ORG.getType() + ") [" + e.getClass().getName() + "] " + e.getMessage(), e);
            }
        }
    }

    /* JADX WARN: Can't fix incorrect switch cases order, some code will duplicate */
    private void buildPhotoFeature(StringBuilder sb, PhotoFeature photoFeature) throws VCardBuildException {
        if (photoFeature != null) {
            try {
                if (!photoFeature.hasPhoto()) {
                    throw new VCardBuildException("PhotoFeature (" + VCardType.PHOTO.getType() + ") exists but is empty.");
                }
                StringBuilder sb2 = new StringBuilder();
                if (photoFeature.hasGroup()) {
                    sb2.append(photoFeature.getGroup());
                    sb2.append(".");
                }
                sb2.append(photoFeature.getTypeString());
                sb2.append(";");
                String str = null;
                if (photoFeature.hasCharset()) {
                    sb2.append("CHARSET=");
                    sb2.append(photoFeature.getCharset().name());
                    sb2.append(";");
                }
                if (photoFeature.isURI()) {
                    sb2.append("VALUE=URI:");
                    sb2.append(photoFeature.getPhotoURI().toString());
                    str = VCardUtils.foldLine(sb2.toString(), this.eol, this.foldingScheme);
                } else {
                    if (!photoFeature.isInline()) {
                        throw new VCardBuildException("PhotoFeature (" + VCardType.PHOTO.getType() + ") is not URI and not Inline, cannot proceed, must be one or the other.");
                    }
                    switch (this.compatMode) {
                        case MS_OUTLOOK:
                            sb2.append("ENCODING=");
                            sb2.append(EncodingType.BASE64.getType());
                            break;
                        case I_PHONE:
                        case KDE_ADDRESS_BOOK:
                        case EVOLUTION:
                        case RFC2426:
                            sb2.append("ENCODING=");
                            sb2.append(photoFeature.getEncodingType().getType());
                            break;
                        case MAC_ADDRESS_BOOK:
                            sb2.append(EncodingType.BASE64.getType());
                            break;
                    }
                    if (photoFeature.hasImageMediaType()) {
                        sb2.append(";");
                        sb2.append("TYPE=");
                        sb2.append(photoFeature.getImageMediaType().getTypeName());
                    }
                    if (photoFeature.hasExtendedParameters()) {
                        buildExtendParameters(photoFeature, sb2);
                    }
                    sb2.append(":");
                    switch (this.compatMode) {
                        case MS_OUTLOOK:
                        case MAC_ADDRESS_BOOK:
                            try {
                                byte[] photo = photoFeature.getPhoto();
                                String encode = photoFeature.isSetCompression() ? Base64Wrapper.encode(photo, Base64Wrapper.OPTIONS.GZIP_COMPRESSION) : Base64Wrapper.encode(photo, Base64Wrapper.OPTIONS.NO_COMPRESSION);
                                String foldLine = VCardUtils.foldLine(sb2.toString(), this.eol, this.binaryFoldingScheme);
                                str = VCardUtils.foldLine(encode, this.eol, this.binaryFoldingScheme);
                                sb.append(foldLine);
                                sb.append(this.eol);
                                sb.append(this.binaryFoldingScheme.getIndent());
                                break;
                            } catch (Exception e) {
                                throw new VCardBuildException(e.getMessage(), e);
                            }
                        case I_PHONE:
                        case KDE_ADDRESS_BOOK:
                        case EVOLUTION:
                        case RFC2426:
                            try {
                                byte[] photo2 = photoFeature.getPhoto();
                                if (photoFeature.isSetCompression()) {
                                    sb2.append(Base64Wrapper.encode(photo2, Base64Wrapper.OPTIONS.GZIP_COMPRESSION));
                                } else {
                                    sb2.append(Base64Wrapper.encode(photo2, Base64Wrapper.OPTIONS.NO_COMPRESSION));
                                }
                                str = VCardUtils.foldLine(sb2.toString(), this.eol, this.binaryFoldingScheme);
                                break;
                            } catch (Exception e2) {
                                throw new VCardBuildException(e2.getMessage(), e2);
                            }
                    }
                }
                sb.append(str);
                switch (this.compatMode) {
                    case MS_OUTLOOK:
                        sb.append(this.eol);
                        sb.append(this.eol);
                        return;
                    case I_PHONE:
                    case MAC_ADDRESS_BOOK:
                    case KDE_ADDRESS_BOOK:
                    case EVOLUTION:
                    case RFC2426:
                        sb.append(this.eol);
                        return;
                    case GMAIL:
                    case IOS_EXPORTER:
                    default:
                        return;
                }
            } catch (Exception e3) {
                throw new VCardBuildException("PhotoFeature (" + VCardType.PHOTO.getType() + ") [" + e3.getClass().getName() + "] " + e3.getMessage(), e3);
            }
        }
    }

    private void buildProductIdFeature(StringBuilder sb, ProductIdFeature productIdFeature) throws VCardBuildException {
        if (productIdFeature != null) {
            try {
                if (!productIdFeature.hasProductId()) {
                    throw new VCardBuildException("ProductIdFeature (" + VCardType.PRODID.getType() + ") exists but is empty.");
                }
                boolean isQuotedPrintable = productIdFeature.isQuotedPrintable();
                StringBuilder sb2 = new StringBuilder();
                if (productIdFeature.hasGroup()) {
                    sb2.append(productIdFeature.getGroup());
                    sb2.append(".");
                }
                sb2.append(productIdFeature.getTypeString());
                if (productIdFeature.hasCharset()) {
                    sb2.append(";CHARSET=");
                    sb2.append(productIdFeature.getCharset().name());
                }
                if (productIdFeature.hasLanguage()) {
                    sb2.append(";LANGUAGE=");
                    sb2.append(productIdFeature.getLanguage().getLanguageCode());
                }
                if (isQuotedPrintable) {
                    sb2.append(";ENCODING=QUOTED-PRINTABLE");
                }
                if (productIdFeature.hasExtendedParameters()) {
                    buildExtendParameters(productIdFeature, sb2);
                }
                sb2.append(":");
                sb2.append(escapeOrEncode(productIdFeature.getProductId(), isQuotedPrintable, productIdFeature.getCharset()));
                sb.append(VCardUtils.foldLine(sb2.toString(), this.eol, this.foldingScheme));
                sb.append(this.eol);
            } catch (Exception e) {
                throw new VCardBuildException("ProductIdFeature (" + VCardType.PRODID.getType() + ") [" + e.getClass().getName() + "] " + e.getMessage(), e);
            }
        }
    }

    private void buildProfileFeature(StringBuilder sb, ProfileFeature profileFeature) throws VCardBuildException {
        try {
            if (profileFeature == null) {
                throw new VCardBuildException("ProfileFeature (" + VCardType.PROFILE.getType() + ") cannot be left null.");
            }
            boolean isQuotedPrintable = profileFeature.isQuotedPrintable();
            String profile = profileFeature.getProfile();
            StringBuilder sb2 = new StringBuilder();
            if (profileFeature.hasGroup()) {
                sb2.append(profileFeature.getGroup());
                sb2.append(".");
            }
            sb2.append(profileFeature.getTypeString());
            if (profileFeature.hasCharset()) {
                sb2.append(";CHARSET=");
                sb2.append(profileFeature.getCharset().name());
            }
            if (profileFeature.hasLanguage()) {
                sb2.append(";LANGUAGE=");
                sb2.append(profileFeature.getLanguage().getLanguageCode());
            }
            if (isQuotedPrintable) {
                sb2.append(";ENCODING=QUOTED-PRINTABLE");
            }
            if (profileFeature.hasExtendedParameters()) {
                buildExtendParameters(profileFeature, sb2);
            }
            sb2.append(":");
            sb2.append(escapeOrEncode(profile, isQuotedPrintable, profileFeature.getCharset()));
            sb.append(VCardUtils.foldLine(sb2.toString(), this.eol, this.foldingScheme));
            sb.append(this.eol);
        } catch (Exception e) {
            throw new VCardBuildException("ProfileFeature (" + VCardType.PROFILE.getType() + ") [" + e.getClass().getName() + "] " + e.getMessage(), e);
        }
    }

    private void buildRevisionFeature(StringBuilder sb, RevisionFeature revisionFeature) throws VCardBuildException {
        if (revisionFeature != null) {
            try {
                if (!revisionFeature.hasRevision()) {
                    throw new VCardBuildException("RevisionFeature (" + VCardType.REV.getType() + ") exists but is empty.");
                }
                StringBuilder sb2 = new StringBuilder();
                if (revisionFeature.hasGroup()) {
                    sb2.append(revisionFeature.getGroup());
                    sb2.append(".");
                }
                sb2.append(revisionFeature.getTypeString());
                if (revisionFeature.hasCharset()) {
                    sb2.append(";CHARSET=");
                    sb2.append(revisionFeature.getCharset().name());
                }
                if (revisionFeature.hasExtendedParameters()) {
                    buildExtendParameters(revisionFeature, sb2);
                }
                sb2.append(":");
                sb2.append(ISOUtils.formatISO8601Date(revisionFeature.getRevision(), ISOFormat.ISO8601_UTC_TIME_EXTENDED));
                sb.append(VCardUtils.foldLine(sb2.toString(), this.eol, this.foldingScheme));
                sb.append(this.eol);
            } catch (Exception e) {
                throw new VCardBuildException("RevisionFeature (" + VCardType.REV.getType() + ") [" + e.getClass().getName() + "] " + e.getMessage(), e);
            }
        }
    }

    private void buildRoleFeature(StringBuilder sb, RoleFeature roleFeature) throws VCardBuildException {
        if (roleFeature != null) {
            try {
                if (!roleFeature.hasRole()) {
                    throw new VCardBuildException("RoleFeature (" + VCardType.ROLE.getType() + ") exists but is empty.");
                }
                boolean isQuotedPrintable = roleFeature.isQuotedPrintable();
                String role = roleFeature.getRole();
                StringBuilder sb2 = new StringBuilder();
                if (roleFeature.hasGroup()) {
                    sb2.append(roleFeature.getGroup());
                    sb2.append(".");
                }
                sb2.append(roleFeature.getTypeString());
                if (roleFeature.hasCharset()) {
                    sb2.append(";CHARSET=");
                    sb2.append(roleFeature.getCharset().name());
                }
                if (roleFeature.hasLanguage()) {
                    sb2.append(";LANGUAGE=");
                    sb2.append(roleFeature.getLanguage().getLanguageCode());
                }
                if (isQuotedPrintable) {
                    sb2.append(";ENCODING=QUOTED-PRINTABLE");
                }
                if (roleFeature.hasExtendedParameters()) {
                    buildExtendParameters(roleFeature, sb2);
                }
                sb2.append(":");
                sb2.append(escapeOrEncode(role, isQuotedPrintable, roleFeature.getCharset()));
                sb.append(VCardUtils.foldLine(sb2.toString(), this.eol, this.foldingScheme));
                sb.append(this.eol);
            } catch (Exception e) {
                throw new VCardBuildException("RoleFeature (" + VCardType.ROLE.getType() + ") [" + e.getClass().getName() + "] " + e.getMessage(), e);
            }
        }
    }

    private void buildSortStringFeature(StringBuilder sb, SortStringFeature sortStringFeature) throws VCardBuildException {
        if (sortStringFeature != null) {
            try {
                if (!sortStringFeature.hasSortString()) {
                    throw new VCardBuildException("SortStringFeature (" + VCardType.SORT_STRING.getType() + ") exists but is empty.");
                }
                boolean isQuotedPrintable = sortStringFeature.isQuotedPrintable();
                StringBuilder sb2 = new StringBuilder();
                if (sortStringFeature.hasGroup()) {
                    sb2.append(sortStringFeature.getGroup());
                    sb2.append(".");
                }
                sb2.append(sortStringFeature.getTypeString());
                if (sortStringFeature.hasCharset()) {
                    sb2.append(";CHARSET=");
                    sb2.append(sortStringFeature.getCharset().name());
                }
                if (sortStringFeature.hasLanguage()) {
                    sb2.append(";LANGUAGE=");
                    sb2.append(sortStringFeature.getLanguage().getLanguageCode());
                }
                if (isQuotedPrintable) {
                    sb2.append(";ENCODING=QUOTED-PRINTABLE");
                }
                if (sortStringFeature.hasExtendedParameters()) {
                    buildExtendParameters(sortStringFeature, sb2);
                }
                sb2.append(":");
                sb2.append(escapeOrEncode(sortStringFeature.getSortString(), isQuotedPrintable, sortStringFeature.getCharset()));
                sb.append(VCardUtils.foldLine(sb2.toString(), this.eol, this.foldingScheme));
                sb.append(this.eol);
            } catch (Exception e) {
                throw new VCardBuildException("SortStringFeature (" + VCardType.SORT_STRING.getType() + ") [" + e.getClass().getName() + "] " + e.getMessage(), e);
            }
        }
    }

    /* JADX WARN: Can't fix incorrect switch cases order, some code will duplicate */
    private void buildSoundFeature(StringBuilder sb, SoundFeature soundFeature) throws VCardBuildException {
        if (soundFeature != null) {
            try {
                if (!soundFeature.hasSound()) {
                    throw new VCardBuildException("SoundFeature (" + VCardType.SOUND.getType() + ") exists but is empty.");
                }
                StringBuilder sb2 = new StringBuilder();
                if (soundFeature.hasGroup()) {
                    sb2.append(soundFeature.getGroup());
                    sb2.append(".");
                }
                sb2.append(soundFeature.getTypeString());
                sb2.append(";");
                String str = null;
                if (soundFeature.hasCharset()) {
                    sb2.append("CHARSET=");
                    sb2.append(soundFeature.getCharset().name());
                    sb2.append(";");
                }
                if (soundFeature.isURI()) {
                    sb2.append("VALUE=URI:");
                    sb2.append(soundFeature.getSoundURI().getPath());
                    str = VCardUtils.foldLine(sb2.toString(), this.eol, this.foldingScheme);
                } else {
                    if (!soundFeature.isInline()) {
                        throw new VCardBuildException("SoundFeature (" + VCardType.SOUND.getType() + ") is not URI and not Inline, cannot proceed, must be one or the other.");
                    }
                    switch (this.compatMode) {
                        case MS_OUTLOOK:
                            sb2.append("ENCODING=");
                            sb2.append(EncodingType.BASE64.getType());
                            break;
                        case I_PHONE:
                        case KDE_ADDRESS_BOOK:
                        case EVOLUTION:
                        case RFC2426:
                            sb2.append("ENCODING=");
                            sb2.append(soundFeature.getEncodingType().getType());
                            break;
                        case MAC_ADDRESS_BOOK:
                            sb2.append(EncodingType.BASE64.getType());
                            break;
                    }
                    if (soundFeature.hasAudioMediaType()) {
                        sb2.append(";");
                        sb2.append("TYPE=");
                        sb2.append(soundFeature.getAudioMediaType().getTypeName());
                    }
                    if (soundFeature.hasExtendedParameters()) {
                        buildExtendParameters(soundFeature, sb2);
                    }
                    sb2.append(":");
                    switch (this.compatMode) {
                        case MS_OUTLOOK:
                        case MAC_ADDRESS_BOOK:
                            try {
                                byte[] sound = soundFeature.getSound();
                                String encode = soundFeature.isSetCompression() ? Base64Wrapper.encode(sound, Base64Wrapper.OPTIONS.GZIP_COMPRESSION) : Base64Wrapper.encode(sound, Base64Wrapper.OPTIONS.NO_COMPRESSION);
                                String foldLine = VCardUtils.foldLine(sb2.toString(), this.eol, this.binaryFoldingScheme);
                                str = VCardUtils.foldLine(encode, this.eol, this.binaryFoldingScheme);
                                sb.append(foldLine);
                                sb.append(this.eol);
                                sb.append(this.binaryFoldingScheme.getIndent());
                                break;
                            } catch (Exception e) {
                                throw new VCardBuildException(e.getMessage(), e);
                            }
                        case I_PHONE:
                        case KDE_ADDRESS_BOOK:
                        case EVOLUTION:
                        case RFC2426:
                            try {
                                byte[] sound2 = soundFeature.getSound();
                                if (soundFeature.isSetCompression()) {
                                    sb2.append(Base64Wrapper.encode(sound2, Base64Wrapper.OPTIONS.GZIP_COMPRESSION));
                                } else {
                                    sb2.append(Base64Wrapper.encode(sound2, Base64Wrapper.OPTIONS.NO_COMPRESSION));
                                }
                                str = VCardUtils.foldLine(sb2.toString(), this.eol, this.binaryFoldingScheme);
                                break;
                            } catch (Exception e2) {
                                throw new VCardBuildException(e2.getMessage(), e2);
                            }
                    }
                }
                sb.append(str);
                switch (this.compatMode) {
                    case MS_OUTLOOK:
                        sb.append(this.eol);
                        sb.append(this.eol);
                        return;
                    case I_PHONE:
                    case MAC_ADDRESS_BOOK:
                    case KDE_ADDRESS_BOOK:
                    case EVOLUTION:
                    case RFC2426:
                        sb.append(this.eol);
                        return;
                    case GMAIL:
                    case IOS_EXPORTER:
                    default:
                        return;
                }
            } catch (Exception e3) {
                throw new VCardBuildException("SoundFeature (" + VCardType.SOUND.getType() + ") [" + e3.getClass().getName() + "] " + e3.getMessage(), e3);
            }
        }
    }

    private void buildSourceFeature(StringBuilder sb, SourceFeature sourceFeature) throws VCardBuildException {
        try {
            if (sourceFeature == null) {
                throw new VCardBuildException("SourceFeature (" + VCardType.SOURCE.getType() + ") cannot be left null.");
            }
            boolean isQuotedPrintable = sourceFeature.isQuotedPrintable();
            String source = sourceFeature.getSource();
            StringBuilder sb2 = new StringBuilder();
            if (sourceFeature.hasGroup()) {
                sb2.append(sourceFeature.getGroup());
                sb2.append(".");
            }
            sb2.append(sourceFeature.getTypeString());
            if (sourceFeature.hasCharset()) {
                sb2.append(";CHARSET=");
                sb2.append(sourceFeature.getCharset().name());
            }
            if (sourceFeature.hasLanguage()) {
                sb2.append(";LANGUAGE=");
                sb2.append(sourceFeature.getLanguage().getLanguageCode());
            }
            if (isQuotedPrintable) {
                sb2.append(";ENCODING=QUOTED-PRINTABLE");
            }
            if (sourceFeature.hasExtendedParameters()) {
                buildExtendParameters(sourceFeature, sb2);
            }
            sb2.append(":");
            sb2.append(escapeOrEncode(source, isQuotedPrintable, sourceFeature.getCharset()));
            sb.append(VCardUtils.foldLine(sb2.toString(), this.eol, this.foldingScheme));
            sb.append(this.eol);
        } catch (Exception e) {
            throw new VCardBuildException("SourceFeature (" + VCardType.SOURCE.getType() + ") [" + e.getClass().getName() + "] " + e.getMessage(), e);
        }
    }

    /* JADX WARN: Can't fix incorrect switch cases order, some code will duplicate */
    private void buildTelephoneFeature(StringBuilder sb, TelephoneFeature telephoneFeature) throws VCardBuildException {
        if (telephoneFeature != null) {
            try {
                if (!telephoneFeature.hasTelephone()) {
                    throw new VCardBuildException("TelephoneFeature (" + VCardType.TEL.getType() + ") exists but is empty.");
                }
                boolean isQuotedPrintable = telephoneFeature.isQuotedPrintable();
                StringBuilder sb2 = new StringBuilder();
                if (telephoneFeature.hasGroup()) {
                    sb2.append(telephoneFeature.getGroup());
                    sb2.append(".");
                }
                sb2.append(telephoneFeature.getTypeString());
                if (telephoneFeature.hasCharset()) {
                    sb2.append(";CHARSET=");
                    sb2.append(telephoneFeature.getCharset().name());
                }
                if (telephoneFeature.hasLanguage()) {
                    sb2.append(";LANGUAGE=");
                    sb2.append(telephoneFeature.getLanguage().getLanguageCode());
                }
                if (isQuotedPrintable) {
                    sb2.append(";ENCODING=QUOTED-PRINTABLE");
                }
                if (telephoneFeature.hasTelephoneParameterTypes()) {
                    sb2.append(";");
                    Iterator<TelephoneParameterType> telephoneParameterTypes = telephoneFeature.getTelephoneParameterTypes();
                    switch (telephoneFeature.getParameterTypeStyle()) {
                        case PARAMETER_LIST:
                            while (telephoneParameterTypes.hasNext()) {
                                TelephoneParameterType next = telephoneParameterTypes.next();
                                sb2.append("TYPE=");
                                sb2.append(next.getType());
                                sb2.append(";");
                            }
                            break;
                        case PARAMETER_VALUE_LIST:
                            sb2.append("TYPE=");
                            while (telephoneParameterTypes.hasNext()) {
                                sb2.append(telephoneParameterTypes.next().getType());
                                sb2.append(",");
                            }
                            break;
                    }
                    sb2.deleteCharAt(sb2.length() - 1);
                }
                if (telephoneFeature.hasExtendedTelephoneParameterTypes()) {
                    Iterator<XTelephoneParameterType> extendedTelephoneParameterTypes = telephoneFeature.getExtendedTelephoneParameterTypes();
                    switch (telephoneFeature.getParameterTypeStyle()) {
                        case PARAMETER_LIST:
                            sb2.append(";");
                            while (extendedTelephoneParameterTypes.hasNext()) {
                                XTelephoneParameterType next2 = extendedTelephoneParameterTypes.next();
                                sb2.append("TYPE=");
                                sb2.append(next2.getXtendedTypeName());
                                if (next2.hasXtendedTypeValue()) {
                                    sb2.append(VCardUtils.LABEL_DELIMETER);
                                    sb2.append(next2.getXtendedTypeValue());
                                }
                                sb2.append(";");
                            }
                            break;
                        case PARAMETER_VALUE_LIST:
                            if (telephoneFeature.hasTelephoneParameterTypes()) {
                                sb2.append(",");
                            } else {
                                sb2.append(";TYPE=");
                            }
                            while (extendedTelephoneParameterTypes.hasNext()) {
                                XTelephoneParameterType next3 = extendedTelephoneParameterTypes.next();
                                sb2.append(next3.getXtendedTypeName());
                                if (next3.hasXtendedTypeValue()) {
                                    sb2.append(VCardUtils.LABEL_DELIMETER);
                                    sb2.append(next3.getXtendedTypeValue());
                                }
                                sb2.append(",");
                            }
                            break;
                    }
                    sb2.deleteCharAt(sb2.length() - 1);
                }
                if (telephoneFeature.hasExtendedParameters()) {
                    buildExtendParameters(telephoneFeature, sb2);
                }
                sb2.append(":");
                sb2.append(escapeOrEncode(telephoneFeature.getTelephone(), isQuotedPrintable, telephoneFeature.getCharset()));
                sb.append(VCardUtils.foldLine(sb2.toString(), this.eol, this.foldingScheme));
                sb.append(this.eol);
            } catch (Exception e) {
                throw new VCardBuildException("TelephoneFeature (" + VCardType.TEL.getType() + ") [" + e.getClass().getName() + "] " + e.getMessage(), e);
            }
        }
    }

    private void buildTimeZoneFeature(StringBuilder sb, TimeZoneFeature timeZoneFeature) throws VCardBuildException {
        if (timeZoneFeature != null) {
            try {
                StringBuilder sb2 = new StringBuilder();
                if (timeZoneFeature.hasGroup()) {
                    sb2.append(timeZoneFeature.getGroup());
                    sb2.append(".");
                }
                sb2.append(timeZoneFeature.getTypeString());
                if (timeZoneFeature.getShortText() == null && timeZoneFeature.getLongText() == null) {
                    sb2.append(":");
                    sb2.append(timeZoneFeature.getIso8601Offset());
                } else {
                    sb2.append(";");
                    sb2.append(TimeZoneParameterType.VALUE.getType());
                    sb2.append("=TEXT:");
                    sb2.append(timeZoneFeature.getIso8601Offset());
                    sb2.append(';');
                    if (timeZoneFeature.getShortText() != null) {
                        sb2.append(timeZoneFeature.getShortText());
                    }
                    sb2.append(';');
                    if (timeZoneFeature.getLongText() != null) {
                        sb2.append(timeZoneFeature.getLongText());
                    }
                }
                sb.append(VCardUtils.foldLine(sb2.toString(), this.eol, this.foldingScheme));
                sb.append(this.eol);
            } catch (Exception e) {
                throw new VCardBuildException("TimeZoneFeature (" + VCardType.TZ.getType() + ") [" + e.getClass().getName() + "] " + e.getMessage(), e);
            }
        }
    }

    private void buildTitleFeature(StringBuilder sb, TitleFeature titleFeature) throws VCardBuildException {
        if (titleFeature != null) {
            try {
                if (!titleFeature.hasTitle()) {
                    throw new VCardBuildException("TitleFeature (" + VCardType.TITLE.getType() + ") exists but is emtpy.");
                }
                boolean isQuotedPrintable = titleFeature.isQuotedPrintable();
                String title = titleFeature.getTitle();
                StringBuilder sb2 = new StringBuilder();
                if (titleFeature.hasGroup()) {
                    sb2.append(titleFeature.getGroup());
                    sb2.append(".");
                }
                sb2.append(titleFeature.getTypeString());
                if (titleFeature.hasCharset()) {
                    sb2.append(";CHARSET=");
                    sb2.append(titleFeature.getCharset().name());
                }
                if (titleFeature.hasLanguage()) {
                    sb2.append(";LANGUAGE=");
                    sb2.append(titleFeature.getLanguage().getLanguageCode());
                }
                if (isQuotedPrintable) {
                    sb2.append(";ENCODING=QUOTED-PRINTABLE");
                }
                if (titleFeature.hasExtendedParameters()) {
                    buildExtendParameters(titleFeature, sb2);
                }
                sb2.append(":");
                sb2.append(escapeOrEncode(title, isQuotedPrintable, titleFeature.getCharset()));
                sb.append(VCardUtils.foldLine(sb2.toString(), this.eol, this.foldingScheme));
                sb.append(this.eol);
            } catch (Exception e) {
                throw new VCardBuildException("TitleFeature (" + VCardType.TITLE.getType() + ") [" + e.getClass().getName() + "] " + e.getMessage(), e);
            }
        }
    }

    private void buildUidFeature(StringBuilder sb, UIDFeature uIDFeature) throws VCardBuildException {
        if (uIDFeature != null) {
            try {
                if (!uIDFeature.hasUID()) {
                    throw new VCardBuildException("UIDFeature (" + VCardType.UID.getType() + ") exists but is empty.");
                }
                boolean isQuotedPrintable = uIDFeature.isQuotedPrintable();
                String uid = uIDFeature.getUID();
                StringBuilder sb2 = new StringBuilder();
                if (uIDFeature.hasGroup()) {
                    sb2.append(uIDFeature.getGroup());
                    sb2.append(".");
                }
                sb2.append(uIDFeature.getTypeString());
                if (uIDFeature.hasCharset()) {
                    sb2.append(";CHARSET=");
                    sb2.append(uIDFeature.getCharset().name());
                }
                if (uIDFeature.hasLanguage()) {
                    sb2.append(";LANGUAGE=");
                    sb2.append(uIDFeature.getLanguage().getLanguageCode());
                }
                if (isQuotedPrintable) {
                    sb2.append(";ENCODING=QUOTED-PRINTABLE");
                }
                if (uIDFeature.hasExtendedParameters()) {
                    buildExtendParameters(uIDFeature, sb2);
                }
                sb2.append(":");
                sb2.append(escapeOrEncode(uid, isQuotedPrintable, uIDFeature.getCharset()));
                sb.append(VCardUtils.foldLine(sb2.toString(), this.eol, this.foldingScheme));
                sb.append(this.eol);
            } catch (Exception e) {
                throw new VCardBuildException("UIDFeature (" + VCardType.UID.getType() + ") [" + e.getClass().getName() + "] " + e.getMessage(), e);
            }
        }
    }

    /* JADX WARN: Can't fix incorrect switch cases order, some code will duplicate */
    private void buildUrlFeature(StringBuilder sb, URLFeature uRLFeature) throws VCardBuildException {
        if (uRLFeature != null) {
            try {
                if (!uRLFeature.hasRawURL()) {
                    throw new VCardBuildException("URLFeature (" + VCardType.URL.getType() + ") exists but is empty.");
                }
                boolean isQuotedPrintable = uRLFeature.isQuotedPrintable();
                String rawURL = uRLFeature.getRawURL();
                StringBuilder sb2 = new StringBuilder();
                if (uRLFeature.hasGroup()) {
                    sb2.append(uRLFeature.getGroup());
                    sb2.append(".");
                }
                sb2.append(uRLFeature.getTypeString());
                switch (this.compatMode) {
                    case MS_OUTLOOK:
                    case I_PHONE:
                    case GMAIL:
                    case MAC_ADDRESS_BOOK:
                        if (uRLFeature.hasURLParameterTypes()) {
                            sb2.append(";");
                            Iterator<URLParameterType> uRLParameterTypes = uRLFeature.getURLParameterTypes();
                            switch (uRLFeature.getParameterTypeStyle()) {
                                case PARAMETER_LIST:
                                    while (uRLParameterTypes.hasNext()) {
                                        URLParameterType next = uRLParameterTypes.next();
                                        sb2.append("TYPE=");
                                        sb2.append(next.getType());
                                        sb2.append(";");
                                    }
                                    break;
                                case PARAMETER_VALUE_LIST:
                                    sb2.append("TYPE=");
                                    while (uRLParameterTypes.hasNext()) {
                                        sb2.append(uRLParameterTypes.next().getType());
                                        sb2.append(",");
                                    }
                                    break;
                            }
                            sb2.deleteCharAt(sb2.length() - 1);
                        }
                        if (uRLFeature.hasExtendedURLParameterTypes()) {
                            Iterator<XURLParameterType> extendedURLParameterTypes = uRLFeature.getExtendedURLParameterTypes();
                            switch (uRLFeature.getParameterTypeStyle()) {
                                case PARAMETER_LIST:
                                    sb2.append(";");
                                    while (extendedURLParameterTypes.hasNext()) {
                                        XURLParameterType next2 = extendedURLParameterTypes.next();
                                        sb2.append("TYPE=");
                                        sb2.append(next2.getXtendedTypeName());
                                        if (next2.hasXtendedTypeValue()) {
                                            sb2.append(VCardUtils.LABEL_DELIMETER);
                                            sb2.append(next2.getXtendedTypeValue());
                                        }
                                        sb2.append(";");
                                    }
                                    break;
                                case PARAMETER_VALUE_LIST:
                                    if (uRLFeature.hasURLParameterTypes()) {
                                        sb2.append(",");
                                    } else {
                                        sb2.append(";TYPE=");
                                    }
                                    while (extendedURLParameterTypes.hasNext()) {
                                        XURLParameterType next3 = extendedURLParameterTypes.next();
                                        sb2.append(next3.getXtendedTypeName());
                                        if (next3.hasXtendedTypeValue()) {
                                            sb2.append(VCardUtils.LABEL_DELIMETER);
                                            sb2.append(next3.getXtendedTypeValue());
                                        }
                                        sb2.append(",");
                                    }
                                    break;
                            }
                            sb2.deleteCharAt(sb2.length() - 1);
                            break;
                        }
                        break;
                }
                if (uRLFeature.hasCharset()) {
                    sb2.append(";CHARSET=");
                    sb2.append(uRLFeature.getCharset().name());
                }
                if (uRLFeature.hasLanguage()) {
                    sb2.append(";LANGUAGE=");
                    sb2.append(uRLFeature.getLanguage().getLanguageCode());
                }
                if (isQuotedPrintable) {
                    sb2.append(";ENCODING=QUOTED-PRINTABLE");
                }
                if (uRLFeature.hasExtendedParameters()) {
                    buildExtendParameters(uRLFeature, sb2);
                }
                sb2.append(":");
                switch (this.compatMode) {
                    case I_PHONE:
                    case GMAIL:
                    case IOS_EXPORTER:
                        sb2.append(VCardUtils.escapeString(rawURL));
                        break;
                    case MAC_ADDRESS_BOOK:
                    default:
                        sb2.append(rawURL);
                        break;
                }
                sb.append(VCardUtils.foldLine(sb2.toString(), this.eol, this.foldingScheme));
                sb.append(this.eol);
            } catch (Exception e) {
                throw new VCardBuildException("URLFeature (" + VCardType.URL.getType() + ") [" + e.getClass().getName() + "] " + e.getMessage(), e);
            }
        }
    }

    private void buildVersionFeature(StringBuilder sb, VersionFeature versionFeature) throws VCardBuildException {
        try {
            if (versionFeature == null) {
                throw new VCardBuildException("Cannot continue because VersionFeature (" + VCardType.VERSION.getType() + ") is null.");
            }
            if (versionFeature.hasGroup()) {
                sb.append(versionFeature.getGroup());
                sb.append(".");
            }
            if (versionFeature.getVersion() == VCardVersion.V2_1) {
                versionFeature.setVersion(VCardVersion.V3_0);
            }
            sb.append(versionFeature.getTypeString());
            if (versionFeature.hasExtendedParameters()) {
                buildExtendParameters(versionFeature, sb);
            }
            sb.append(":");
            sb.append(versionFeature.getVersion().getVersion());
            sb.append(this.eol);
        } catch (Exception e) {
            throw new VCardBuildException("VersionFeature (" + VCardType.VERSION.getType() + ") [" + e.getClass().getName() + "] " + e.getMessage(), e);
        }
    }

    private String escapeOrEncode(String str, boolean z, Charset charset) throws EncoderException, UnsupportedEncodingException {
        if (!z) {
            return VCardUtils.escapeString(str);
        }
        if (charset == null) {
            charset = Charset.defaultCharset();
        }
        if (this.qpCodec == null) {
            this.qpCodec = new QuotedPrintableCodec();
        }
        return this.qpCodec.encode(str, charset.name());
    }

    private void handleError(String str, Throwable th, ErrorSeverity errorSeverity) {
        VCardError vCardError = new VCardError();
        vCardError.setErrorMessage(str);
        vCardError.setSeverity(errorSeverity);
        if (th != null) {
            vCardError.setError(th);
        }
        ((VCardErrorHandling) this.vcard).addError(vCardError);
    }

    private void handleError(String str, ErrorSeverity errorSeverity) {
        handleError(str, null, errorSeverity);
    }

    public String buildVCardString() {
        if (this.vcard == null) {
            throw new VCardException("Cannot build a null VCard.");
        }
        StringBuilder sb = new StringBuilder();
        try {
            buildBeginFeature(sb, this.vcard.getBegin());
        } catch (VCardBuildException e) {
            if (this.isThrowsExceptions) {
                throw new VCardException(e.getMessage(), e);
            }
            handleError(e.getMessage(), e, ErrorSeverity.FATAL);
        }
        try {
            buildVersionFeature(sb, this.vcard.getVersion());
        } catch (VCardBuildException e2) {
            if (this.isThrowsExceptions) {
                throw new VCardException(e2.getMessage(), e2);
            }
            handleError(e2.getMessage(), e2, ErrorSeverity.FATAL);
        }
        try {
            buildNameFeature(sb, this.vcard.getName());
        } catch (VCardBuildException e3) {
            if (this.isThrowsExceptions) {
                throw new VCardException(e3.getMessage(), e3);
            }
            handleError(e3.getMessage(), e3, ErrorSeverity.FATAL);
        }
        try {
            buildFormattedNameFeature(sb, this.vcard.getFormattedName());
        } catch (VCardBuildException e4) {
            if (this.isThrowsExceptions) {
                throw new VCardException(e4.getMessage(), e4);
            }
            handleError(e4.getMessage(), e4, ErrorSeverity.FATAL);
        }
        if (this.vcard.hasDisplayableNameFeature()) {
            try {
                buildDisplayableNameFeature(sb, this.vcard.getDisplayableNameFeature());
            } catch (VCardBuildException e5) {
                if (this.isThrowsExceptions) {
                    throw new VCardException(e5.getMessage(), e5);
                }
                handleError(e5.getMessage(), e5, ErrorSeverity.FATAL);
            }
        }
        if (this.vcard.hasProfile()) {
            try {
                buildProfileFeature(sb, this.vcard.getProfile());
            } catch (VCardBuildException e6) {
                if (this.isThrowsExceptions) {
                    throw new VCardException(e6.getMessage(), e6);
                }
                handleError(e6.getMessage(), e6, ErrorSeverity.FATAL);
            }
        }
        if (this.vcard.hasSource()) {
            try {
                buildSourceFeature(sb, this.vcard.getSource());
            } catch (VCardBuildException e7) {
                if (this.isThrowsExceptions) {
                    throw new VCardException(e7.getMessage(), e7);
                }
                handleError(e7.getMessage(), e7, ErrorSeverity.FATAL);
            }
        }
        if (this.vcard.hasNicknames()) {
            try {
                buildNicknames(sb, this.vcard.getNicknames());
            } catch (VCardBuildException e8) {
                if (this.isThrowsExceptions) {
                    throw new VCardException(e8.getMessage(), e8);
                }
                handleError(e8.getMessage(), e8, ErrorSeverity.WARNING);
            }
        }
        if (this.vcard.hasTitle()) {
            try {
                buildTitleFeature(sb, this.vcard.getTitle());
            } catch (VCardBuildException e9) {
                if (this.isThrowsExceptions) {
                    throw new VCardException(e9.getMessage(), e9);
                }
                handleError(e9.getMessage(), e9, ErrorSeverity.WARNING);
            }
        }
        if (this.vcard.hasRole()) {
            try {
                buildRoleFeature(sb, this.vcard.getRole());
            } catch (VCardBuildException e10) {
                if (this.isThrowsExceptions) {
                    throw new VCardException(e10.getMessage(), e10);
                }
                handleError(e10.getMessage(), e10, ErrorSeverity.WARNING);
            }
        }
        if (this.vcard.hasGeographicPosition()) {
            try {
                buildGeographicPositionFeature(sb, this.vcard.getGeographicPosition());
            } catch (VCardBuildException e11) {
                if (this.isThrowsExceptions) {
                    throw new VCardException(e11.getMessage(), e11);
                }
                handleError(e11.getMessage(), e11, ErrorSeverity.WARNING);
            }
        }
        if (this.vcard.hasOrganizations()) {
            try {
                buildOrganization(sb, this.vcard.getOrganizations());
            } catch (VCardBuildException e12) {
                if (this.isThrowsExceptions) {
                    throw new VCardException(e12.getMessage(), e12);
                }
                handleError(e12.getMessage(), e12, ErrorSeverity.WARNING);
            }
        }
        if (this.vcard.hasMailer()) {
            try {
                buildMailerFeature(sb, this.vcard.getMailer());
            } catch (VCardBuildException e13) {
                if (this.isThrowsExceptions) {
                    throw new VCardException(e13.getMessage(), e13);
                }
                handleError(e13.getMessage(), e13, ErrorSeverity.WARNING);
            }
        }
        if (this.vcard.hasTimeZone()) {
            try {
                buildTimeZoneFeature(sb, this.vcard.getTimeZone());
            } catch (VCardBuildException e14) {
                if (this.isThrowsExceptions) {
                    throw new VCardException(e14.getMessage(), e14);
                }
                handleError(e14.getMessage(), e14, ErrorSeverity.WARNING);
            }
        }
        if (this.vcard.hasURLs()) {
            Iterator<URLFeature> uRLs = this.vcard.getURLs();
            while (uRLs.hasNext()) {
                try {
                    buildUrlFeature(sb, uRLs.next());
                } catch (VCardBuildException e15) {
                    if (this.isThrowsExceptions) {
                        throw new VCardException(e15.getMessage(), e15);
                    }
                    handleError(e15.getMessage(), e15, ErrorSeverity.WARNING);
                }
            }
        }
        if (this.vcard.hasRevision()) {
            try {
                buildRevisionFeature(sb, this.vcard.getRevision());
            } catch (VCardBuildException e16) {
                if (this.isThrowsExceptions) {
                    throw new VCardException(e16.getMessage(), e16);
                }
                handleError(e16.getMessage(), e16, ErrorSeverity.WARNING);
            }
        }
        if (this.vcard.hasUID()) {
            try {
                buildUidFeature(sb, this.vcard.getUID());
            } catch (VCardBuildException e17) {
                if (this.isThrowsExceptions) {
                    throw new VCardException(e17.getMessage(), e17);
                }
                handleError(e17.getMessage(), e17, ErrorSeverity.WARNING);
            }
        }
        if (this.vcard.hasBirthday()) {
            try {
                buildBirthdayFeature(sb, this.vcard.getBirthDay());
            } catch (VCardBuildException e18) {
                if (this.isThrowsExceptions) {
                    throw new VCardException(e18.getMessage(), e18);
                }
                handleError(e18.getMessage(), e18, ErrorSeverity.WARNING);
            }
        }
        if (this.vcard.hasAddresses()) {
            Iterator<AddressFeature> addresses = this.vcard.getAddresses();
            while (addresses.hasNext()) {
                AddressFeature next = addresses.next();
                try {
                    buildAddressFeature(sb, next);
                } catch (VCardBuildException e19) {
                    if (this.isThrowsExceptions) {
                        throw new VCardException(e19.getMessage(), e19);
                    }
                    handleError(e19.getMessage(), e19, ErrorSeverity.WARNING);
                }
                if (this.vcard.hasLabel(next)) {
                    try {
                        buildLabelFeature(sb, this.vcard.getLabelFor(next));
                    } catch (VCardBuildException e20) {
                        if (this.isThrowsExceptions) {
                            throw new VCardException(e20.getMessage(), e20);
                        }
                        handleError(e20.getMessage(), e20, ErrorSeverity.WARNING);
                    }
                }
            }
        }
        if (this.vcard.hasTelephoneNumbers()) {
            Iterator<TelephoneFeature> telephoneNumbers = this.vcard.getTelephoneNumbers();
            while (telephoneNumbers.hasNext()) {
                try {
                    buildTelephoneFeature(sb, telephoneNumbers.next());
                } catch (VCardBuildException e21) {
                    if (this.isThrowsExceptions) {
                        throw new VCardException(e21.getMessage(), e21);
                    }
                    handleError(e21.getMessage(), e21, ErrorSeverity.WARNING);
                }
            }
        }
        if (this.vcard.hasEmails()) {
            Iterator<EmailFeature> emails = this.vcard.getEmails();
            while (emails.hasNext()) {
                try {
                    buildEmailFeature(sb, emails.next());
                } catch (VCardBuildException e22) {
                    if (this.isThrowsExceptions) {
                        throw new VCardException(e22.getMessage(), e22);
                    }
                    handleError(e22.getMessage(), e22, ErrorSeverity.WARNING);
                }
            }
        }
        if (this.vcard.hasNotes()) {
            Iterator<NoteFeature> notes = this.vcard.getNotes();
            while (notes.hasNext()) {
                try {
                    buildNoteFeature(sb, notes.next());
                } catch (VCardBuildException e23) {
                    if (this.isThrowsExceptions) {
                        throw new VCardException(e23.getMessage(), e23);
                    }
                    handleError(e23.getMessage(), e23, ErrorSeverity.WARNING);
                }
            }
        }
        if (this.vcard.hasCategories()) {
            try {
                buildCategoriesFeature(sb, this.vcard.getCategories());
            } catch (VCardBuildException e24) {
                if (this.isThrowsExceptions) {
                    throw new VCardException(e24.getMessage(), e24);
                }
                handleError(e24.getMessage(), e24, ErrorSeverity.WARNING);
            }
        }
        if (this.vcard.hasSecurityClass()) {
            try {
                buildClassFeature(sb, this.vcard.getSecurityClass());
            } catch (VCardBuildException e25) {
                if (this.isThrowsExceptions) {
                    throw new VCardException(e25.getMessage(), e25);
                }
                handleError(e25.getMessage(), e25, ErrorSeverity.WARNING);
            }
        }
        if (this.vcard.hasProductId()) {
            try {
                buildProductIdFeature(sb, this.vcard.getProductId());
            } catch (VCardBuildException e26) {
                if (this.isThrowsExceptions) {
                    throw new VCardException(e26.getMessage(), e26);
                }
                handleError(e26.getMessage(), e26, ErrorSeverity.WARNING);
            }
        }
        if (this.vcard.hasSortString()) {
            try {
                buildSortStringFeature(sb, this.vcard.getSortString());
            } catch (VCardBuildException e27) {
                if (this.isThrowsExceptions) {
                    throw new VCardException(e27.getMessage(), e27);
                }
                handleError(e27.getMessage(), e27, ErrorSeverity.WARNING);
            }
        }
        if (this.vcard.hasKeys()) {
            Iterator<KeyFeature> keys = this.vcard.getKeys();
            while (keys.hasNext()) {
                try {
                    buildKeyFeature(sb, keys.next());
                } catch (VCardBuildException e28) {
                    if (this.isThrowsExceptions) {
                        throw new VCardException(e28.getMessage(), e28);
                    }
                    handleError(e28.getMessage(), e28, ErrorSeverity.WARNING);
                }
            }
        }
        if (this.vcard.hasPhotos()) {
            Iterator<PhotoFeature> photos = this.vcard.getPhotos();
            while (photos.hasNext()) {
                try {
                    buildPhotoFeature(sb, photos.next());
                } catch (VCardBuildException e29) {
                    if (this.isThrowsExceptions) {
                        throw new VCardException(e29.getMessage(), e29);
                    }
                    handleError(e29.getMessage(), e29, ErrorSeverity.WARNING);
                }
            }
        }
        if (this.vcard.hasLogos()) {
            Iterator<LogoFeature> logos = this.vcard.getLogos();
            while (logos.hasNext()) {
                try {
                    buildLogoFeature(sb, logos.next());
                } catch (VCardBuildException e30) {
                    if (this.isThrowsExceptions) {
                        throw new VCardException(e30.getMessage(), e30);
                    }
                    handleError(e30.getMessage(), e30, ErrorSeverity.WARNING);
                }
            }
        }
        if (this.vcard.hasSounds()) {
            Iterator<SoundFeature> sounds = this.vcard.getSounds();
            while (sounds.hasNext()) {
                try {
                    buildSoundFeature(sb, sounds.next());
                } catch (VCardBuildException e31) {
                    if (this.isThrowsExceptions) {
                        throw new VCardException(e31.getMessage(), e31);
                    }
                    handleError(e31.getMessage(), e31, ErrorSeverity.WARNING);
                }
            }
        }
        if (this.vcard.hasAgents()) {
            Iterator<AgentFeature> agents = this.vcard.getAgents();
            while (agents.hasNext()) {
                try {
                    buildAgentFeature(sb, agents.next());
                } catch (VCardBuildException e32) {
                    if (this.isThrowsExceptions) {
                        throw new VCardException(e32.getMessage(), e32);
                    }
                    handleError(e32.getMessage(), e32, ErrorSeverity.WARNING);
                }
            }
        }
        if (this.vcard.hasIMPPs()) {
            Iterator<IMPPFeature> iMPPs = this.vcard.getIMPPs();
            while (iMPPs.hasNext()) {
                try {
                    buildImppFeature(sb, iMPPs.next());
                } catch (VCardBuildException e33) {
                    if (this.isThrowsExceptions) {
                        throw new VCardException(e33.getMessage(), e33);
                    }
                    handleError(e33.getMessage(), e33, ErrorSeverity.WARNING);
                }
            }
        }
        if (this.vcard.hasExtendedTypes()) {
            Iterator<ExtendedFeature> extendedTypes = this.vcard.getExtendedTypes();
            while (extendedTypes.hasNext()) {
                try {
                    buildExtendedFeature(sb, extendedTypes.next());
                } catch (VCardBuildException e34) {
                    if (this.isThrowsExceptions) {
                        throw new VCardException(e34.getMessage(), e34);
                    }
                    handleError(e34.getMessage(), e34, ErrorSeverity.WARNING);
                }
            }
        }
        try {
            buildEndFeature(sb, this.vcard.getEnd());
        } catch (VCardBuildException e35) {
            if (this.isThrowsExceptions) {
                throw new VCardException(e35.getMessage(), e35);
            }
            handleError(e35.getMessage(), e35, ErrorSeverity.FATAL);
        }
        return sb.toString();
    }

    public VCard getVCard() {
        return this.vcard;
    }

    public boolean hasErrors() {
        if (this.vcard instanceof VCardErrorHandling) {
            return ((VCardErrorHandling) this.vcard).hasErrors();
        }
        return false;
    }

    public void reset() {
        setOutputVersion(null);
        setFoldingScheme(null);
        setBinaryfoldingScheme(null);
        setCompatibilityMode(null);
        setEOL(null);
        this.vcard = null;
    }

    public void setBinaryfoldingScheme(BinaryFoldingScheme binaryFoldingScheme) {
        if (binaryFoldingScheme == null) {
            this.binaryFoldingScheme = BinaryFoldingScheme.MIME_DIR;
        } else {
            this.binaryFoldingScheme = binaryFoldingScheme;
        }
    }

    public void setCompatibilityMode(CompatibilityMode compatibilityMode) {
        if (compatibilityMode == null) {
            this.compatMode = CompatibilityMode.RFC2426;
        } else {
            this.compatMode = compatibilityMode;
        }
    }

    public void setEOL(String str) {
        if (str == null) {
            this.eol = VCardUtils.CRLF;
        } else {
            this.eol = new String(str);
        }
    }

    public void setFoldingScheme(FoldingScheme foldingScheme) {
        if (foldingScheme == null) {
            this.foldingScheme = FoldingScheme.MIME_DIR;
        } else {
            this.foldingScheme = foldingScheme;
        }
    }

    public void setOutputVersion(VCardVersion vCardVersion) throws VCardException {
        if (vCardVersion == null) {
            this.outputVersion = VCardVersion.V3_0;
        } else {
            if (vCardVersion == VCardVersion.V2_1 || vCardVersion == VCardVersion.V4_0) {
                throw new VCardException("Version " + vCardVersion + " not supported.");
            }
            this.outputVersion = vCardVersion;
        }
    }

    public void setVCard(VCard vCard) throws VCardException {
        if (vCard == null) {
            throw new VCardException("Cannot set a null vcard.");
        }
        this.vcard = vCard;
        if (vCard instanceof VCardErrorHandling) {
            this.isThrowsExceptions = ((VCardErrorHandling) vCard).isThrowExceptions();
        }
    }
}
