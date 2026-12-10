/****************************************************************************************
 Extension Name: EXT004MI/UpdCINACC
 Type: ExtendM3Transaction
 Script Author: Amit Powar
 Date: 2026-11-24
 Description:
 Updates the voucher number (EZVONO) and transfer number(EZTFAM) in table CINACC
 for a given accounting event and transaction combination.

 Revision History:
 Name                    Date             Version          Description of Changes
 Amit Powar              2026-11-24       1.0              Initial development - IRD-INA-00010-CAS3xx Blocco Contabilizzazione CA
*****************************************************************************************/
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

public class UpdCINACC extends ExtendM3Transaction {
  private final MIAPI mi
  private final DatabaseAPI database
  private final ProgramAPI program
  private final MessageAPI message

  private static final int BLOCK_VONO = 99999999
  private static final int BLOCK_TFAM = 1
  private static final int MAX_RECORDS = 9900

  private int updatedCount = 0

  private int iCONO
  private String iDIVI
  private int iZTDA
  private String iEVEN
  private String iVSER
  private int iYEA4
  private int iZACD
  private String userLanguage

  public UpdCINACC(MIAPI mi,DatabaseAPI database, ProgramAPI program, MessageAPI message) {
    this.mi = mi
    this.database = database
    this.program = program
    this.message = message
  }

  public void main() {
    userLanguage = program.getLDAZD().get("LANC") as String
    int currentCompany = program.getLDAZD().CONO
    iCONO = mi.in.get("CONO") == null ? currentCompany : (Integer) mi.in.get("CONO")
    iDIVI = mi.in.get("DIVI") == null ? "" : mi.in.get("DIVI").toString().trim()
    iZTDA = mi.in.get("ZTDA") == null ? 0 : (Integer) mi.in.get("ZTDA")
    iEVEN = mi.in.get("EVEN") == null ? "" : mi.in.get("EVEN").toString().trim()
    iVSER = mi.in.get("VSER") == null ? "" : mi.in.get("VSER").toString().trim()
    iYEA4 = mi.in.get("YEA4") == null ? 0 : (Integer) mi.in.get("YEA4")
    iZACD = mi.in.get("ZACD") == null ? 0 : (Integer) mi.in.get("ZACD")
    
    if(!isValidCompany(iCONO)){
      mi.error(message.getMessage("MVX", userLanguage, "WCO0103", [iCONO.toString()]))
      return 
    }
    if(!isValidDivision(iCONO,iDIVI)){
      mi.error(message.getMessage("MVX", userLanguage, "WDI0103", [iDIVI]))
      return 
    }
    if(!calendarDateExists(iCONO,iDIVI,iZTDA)){
      mi.error(message.getMessage("MVX", userLanguage, "WTD0103", [iZTDA.toString()]))
      return 
    }
    if (!iEVEN.isEmpty() && !eventExists(iCONO,iEVEN)) {
      mi.error(message.getMessage("MVX", userLanguage, "WEV0203", [iEVEN]))
      return 
    }
    if (!voucherSeriesExists(iCONO,iDIVI,iVSER)) {
      mi.error(message.getMessage("MVX", userLanguage, "WVSE103", [iVSER]))
      return 
    }
    String stringYEA4 = iYEA4.toString() + "0101"
    if(!calendarDateExists(iCONO,iDIVI,Integer.parseInt(stringYEA4))){
      mi.error(message.getMessage("MVX", userLanguage, "WYEA103", [iYEA4.toString()]))
      return 
    }
    
    if(!calendarDateExists(iCONO,iDIVI,iZACD)){
      mi.error(message.getMessage("MVX", userLanguage, "WACD103", [iZACD.toString()]))
      return 
    }
        
    ExpressionFactory expression = database.getExpressionFactory("CINACC")
    expression = expression.eq("EZTFAM", "0")
    if (!iEVEN.isEmpty()) {
      expression = expression.and(expression.eq("EZEVEN", iEVEN))
    }
    expression = expression.and(expression.le("EZTRDT", iZTDA.toString()))
    
    DBAction query = database.table("CINACC").index("00").matching(expression).selection("EZCONO", "EZDIVI", "EZEVEN", "EZTRDT", "EZVSER", "EZYEA4", "EZVONO",
                   "EZACDT", "EZTFAM", "EZLMDT", "EZCHNO", "EZCHID").build()
    DBContainer container = query.getContainer()
    container.set("EZCONO", iCONO)
    container.set("EZDIVI", iDIVI)
    
    // Sets the voucher/transfer blocking values and the audit fields on the locked record, then updates it
    Closure<Integer> updateCallBack = { LockedResult lockedResult ->
      lockedResult.set("EZVSER", iVSER)
      lockedResult.set("EZYEA4", iYEA4)
      lockedResult.set("EZVONO", BLOCK_VONO)
      lockedResult.set("EZACDT", iZACD)
      lockedResult.set("EZTFAM", BLOCK_TFAM)
      lockedResult.set("EZLMDT", LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd")).toInteger())
      lockedResult.set("EZCHNO", lockedResult.getInt("EZCHNO") + 1)
      lockedResult.set("EZCHID", program.getUser())

      lockedResult.update()
      updatedCount++
    }

    // Called for each record found by readAll; locks the record and passes it to updateCallBack
    Closure<?> readCallBack = { DBContainer data ->
      query.readLock(data, updateCallBack)
    }

    query.readAll(container, 2, MAX_RECORDS, readCallBack)

    if (updatedCount == 0) {
      // Record does not exist
      mi.error(message.getMessage("MVX", userLanguage, "XRE0103", []))
      return
    }
    // Return the final count of updated records
    mi.outData.put("ZCNT", String.valueOf(updatedCount))
    mi.write()
  }
  
  /**
   * Validates that the specified company exists in M3.
   * @return true if the company exists; 
   * otherwise false
   */
  private boolean isValidCompany(int inCONO) {
    DBAction dbActionCMNCMP = database.table("CMNCMP").index("00").selection("JICONO").build()
    DBContainer dbContainerCMNCMP = dbActionCMNCMP.getContainer()
    dbContainerCMNCMP.set("JICONO", inCONO)
    return dbActionCMNCMP.read(dbContainerCMNCMP)
  }
  
  /**
   * Validates that the specified company and division exist in M3 (table CMNDIV).
   * @return true if the division exists for the company; otherwise false
   */
  private boolean isValidDivision(int inCONO, String inDIVI) {
    DBAction dbActionCMNDIV = database.table("CMNDIV").index("00").selection("CCCONO","CCDIVI").build()
    DBContainer dbContainerCMNDIV = dbActionCMNDIV.getContainer()
    dbContainerCMNDIV.set("CCCONO", inCONO)
    dbContainerCMNDIV.set("CCDIVI", inDIVI)
    return dbActionCMNDIV.read(dbContainerCMNDIV)
  }
  
  /**
   * Checks that the given date (yyyyMMdd) exists in the system calendar (CRS900, table CSYCAL)
   * for the given company and division.
   * @return true if the date exists; otherwise false
   */
  private boolean calendarDateExists(int inCONO,String inDIVI,int inDate) {
    DBAction dbAction = database.table("CSYCAL").index("00").selection("CDCONO","CDDIVI","CDYMD8").build()
    DBContainer containerCSYCAL = dbAction.getContainer()
    containerCSYCAL.set("CDCONO", inCONO)
    containerCSYCAL.set("CDDIVI", inDIVI)
    containerCSYCAL.set("CDYMD8", inDate)
    return dbAction.read(containerCSYCAL)
  }
  
  /**
   * Checks that the accounting event exists in CRS375 (table CAEVEN).
   * The division part of the key is blank.
   */
  private boolean eventExists(int inCONO,String inEVEN) {
    DBAction dbAction = database.table("CAEVEN").index("00").selection("CNCONO","CNDIVI","CNEVEN").build()
    DBContainer containerCAEVEN = dbAction.getContainer()
    containerCAEVEN.set("CNCONO", inCONO)
    containerCAEVEN.set("CNDIVI", "")
    containerCAEVEN.set("CNEVEN", inEVEN)
    return dbAction.read(containerCAEVEN)
  }
  
  /**
   * Checks that the voucher number series exists in CRS410 (table CSYNBV).
   * Key: company, division, voucher number type (blank), voucher series.
   */
  private boolean voucherSeriesExists(int inCONO,String inDIVI,String inVSER) {
    boolean recordexist = false
    DBAction dbAction = database.table("CSYNBV").index("00").selection("DVCONO","DVDIVI","DVVONT","DVVSER").build()
    DBContainer containerCSYNBV = dbAction.getContainer()
    containerCSYNBV.set("DVCONO", inCONO)
    containerCSYNBV.set("DVDIVI", inDIVI)
    containerCSYNBV.set("DVVONT", ' ' as char)
    containerCSYNBV.set("DVVSER", inVSER)
    //Closure to set the flag true
    Closure<?> readCSYNBV = { DBContainer data ->
      recordexist = true
    }
    dbAction.readAll(containerCSYNBV, 4, 1, readCSYNBV)
    return recordexist
  }
}